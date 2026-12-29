package com.ggguille.shortener;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.AccessTarget.CodeUnitAccessTarget;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaConstructor;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Collections;
import java.util.Date;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;

/** Enforces section 3 of .claude/skills/ddd-fcis/SKILL.md. Never weaken a rule to get green. */
@AnalyzeClasses(
    packages = ArchitectureTest.ROOT,
    importOptions = {
      ImportOption.DoNotIncludeTests.class,
      ImportOption.DoNotIncludePackageInfos.class
    })
class ArchitectureTest {

  static final String ROOT = "com.ggguille.shortener";

  private static final Set<Class<?>> RANDOM_GENERATORS =
      Set.of(
          Random.class,
          SecureRandom.class,
          ThreadLocalRandom.class,
          SplittableRandom.class,
          RandomGenerator.class,
          RandomGeneratorFactory.class);

  /**
   * The {@code Clock} factories that read the system clock; {@code fixed}, {@code offset} and
   * {@code tick} do not.
   */
  private static final Set<String> SYSTEM_CLOCK_FACTORIES =
      Set.of(
          "system", "systemUTC", "systemDefaultZone", "tickMillis", "tickSeconds", "tickMinutes");

  @ArchTest
  static final ArchRule domain_depends_only_on_java_and_its_own_domain =
      classes()
          .that()
          .resideInAPackage("..domain..")
          .should(
              haveNoDependency(
                  "depend only on java.. and the domain of their own context",
                  dependency ->
                      !isJava(target(dependency))
                          && !(isDomain(target(dependency)) && isSameContext(dependency))));

  @ArchTest
  static final ArchRule domain_classes_are_immutable_building_blocks =
      classes()
          .that()
          .resideInAPackage("..domain..")
          .and()
          .doNotHaveModifier(JavaModifier.SYNTHETIC)
          .should(beRecordSealedInterfaceEnumOrFinalUtilityClass());

  @ArchTest
  static final ArchRule domain_and_application_do_not_depend_on_adapters =
      noClasses()
          .that()
          .resideInAnyPackage("..domain..", "..application..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage("..adapters..");

  @ArchTest
  static final ArchRule contexts_do_not_depend_on_the_domain_of_another_context =
      classes()
          .that()
          .resideInAPackage(ROOT + ".*..")
          .should(
              haveNoDependency(
                  "not depend on the domain of another context",
                  dependency -> isDomain(target(dependency)) && !isSameContext(dependency)));

  @ArchTest
  static final ArchRule domain_does_not_obtain_time_randomness_or_environment =
      classes()
          .that()
          .resideInAPackage("..domain..")
          .should(notObtainTimeRandomnessOrEnvironment())
          .andShould(
              haveNoDependency(
                  "not use random generators",
                  dependency ->
                      RANDOM_GENERATORS.stream().anyMatch(target(dependency)::isEquivalentTo)))
          .because(
              "the shell passes time, random values and environment to the domain as parameters");

  private static ArchCondition<JavaClass> haveNoDependency(
      String description, Predicate<Dependency> forbidden) {
    return new ArchCondition<>(description) {
      @Override
      public void check(JavaClass item, ConditionEvents events) {
        item.getDirectDependenciesFromSelf().stream()
            .filter(forbidden)
            .forEach(dependency ->
                events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription())));
      }
    };
  }

  private static ArchCondition<JavaClass> notObtainTimeRandomnessOrEnvironment() {
    return new ArchCondition<>("not obtain time, randomness or environment by themselves") {
      @Override
      public void check(JavaClass item, ConditionEvents events) {
        item.getAccessesFromSelf().stream()
            .filter(ArchitectureTest::obtainsTimeRandomnessOrEnvironment)
            .forEach(access ->
                events.add(SimpleConditionEvent.violated(access, access.getDescription())));
      }
    };
  }

  /**
   * Accesses cover calls, method references such as {@code Instant::now}, and fields such as {@code
   * System.out}.
   */
  private static boolean obtainsTimeRandomnessOrEnvironment(JavaAccess<?> access) {
    JavaClass owner = access.getTargetOwner();
    String member = access.getTarget().getName();
    return (member.equals("now") && (owner.getPackageName() + ".").startsWith("java.time."))
        || (owner.isEquivalentTo(Clock.class) && SYSTEM_CLOCK_FACTORIES.contains(member))
        || (owner.isEquivalentTo(Date.class)
            && member.equals(JavaConstructor.CONSTRUCTOR_NAME)
            && hasParameterCount(access, 0))
        || (owner.isEquivalentTo(UUID.class) && member.equals("randomUUID"))
        || ((owner.isEquivalentTo(Math.class) || owner.isEquivalentTo(StrictMath.class))
            && member.equals("random"))
        || (owner.isEquivalentTo(Collections.class)
            && member.equals("shuffle")
            && hasParameterCount(access, 1))
        || owner.isEquivalentTo(System.class)
        || owner.isEquivalentTo(Runtime.class);
  }

  private static boolean hasParameterCount(JavaAccess<?> access, int count) {
    return access.getTarget() instanceof CodeUnitAccessTarget target
        && target.getRawParameterTypes().size() == count;
  }

  private static ArchCondition<JavaClass> beRecordSealedInterfaceEnumOrFinalUtilityClass() {
    return new ArchCondition<>("be records, sealed interfaces, enums or final utility classes") {
      @Override
      public void check(JavaClass item, ConditionEvents events) {
        boolean allowed =
            item.isRecord()
                || item.isEnum()
                || (item.isInterface() && item.isSealed())
                || isFinalUtilityClass(item);
        if (!allowed) {
          events.add(
              SimpleConditionEvent.violated(
                  item,
                  item.getDescription()
                      + " is not a record, sealed interface, enum or final utility class in "
                      + item.getSourceCodeLocation()));
        }
      }
    };
  }

  private static boolean isFinalUtilityClass(JavaClass item) {
    return !item.isInterface()
        && item.getModifiers().contains(JavaModifier.FINAL)
        && item.getConstructors().stream()
            .allMatch(constructor -> constructor.getModifiers().contains(JavaModifier.PRIVATE))
        && item.getMethods().stream()
            .allMatch(method -> method.getModifiers().contains(JavaModifier.STATIC))
        && item.getFields().stream()
            .allMatch(field ->
                field.getModifiers().containsAll(Set.of(JavaModifier.STATIC, JavaModifier.FINAL)));
  }

  /** The element type for arrays, so that {@code Foo[]} counts as a dependency on {@code Foo}. */
  private static JavaClass target(Dependency dependency) {
    return dependency.getTargetClass().getBaseComponentType();
  }

  private static boolean isJava(JavaClass javaClass) {
    return javaClass.isPrimitive() || javaClass.getPackageName().startsWith("java.");
  }

  private static boolean isDomain(JavaClass javaClass) {
    return context(javaClass)
        .filter(context ->
            (javaClass.getPackageName() + ".").startsWith(ROOT + "." + context + ".domain."))
        .isPresent();
  }

  private static boolean isSameContext(Dependency dependency) {
    return context(dependency.getOriginClass()).equals(context(target(dependency)));
  }

  /** The bounded context is the first package segment below {@link #ROOT}. */
  private static Optional<String> context(JavaClass javaClass) {
    String packageName = javaClass.getPackageName();
    return packageName.startsWith(ROOT + ".")
        ? Optional.of(packageName.substring(ROOT.length() + 1).split("\\.", -1)[0])
        : Optional.empty();
  }
}
