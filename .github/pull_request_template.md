## Linked issue

Closes #

## OpenSpec change

<!-- Path to the change folder. For work without one (such as a chore), write "N/A" and why. -->

`openspec/changes/<name>/`

## Summary

<!-- What changes and why. State explicitly any edit to `.github/workflows/` or `infra/`. -->

## ddd-fcis checklist

<!-- From .claude/skills/ddd-fcis/SKILL.md. If an item does not apply, mark it "N/A" and say why. -->

- [ ] No I/O, framework or time/random calls in `domain/`.
- [ ] Business rules live only in `domain/`; shell has no business `if`.
- [ ] Names match `docs/glossary.md`; new terms were added.
- [ ] Every new scenario has a test; domain tests use no mocks.
- [ ] ArchUnit test still passes and was not weakened.

## Security checklist

- [ ] STRIDE threats created or changed by this PR are covered in the OpenSpec proposal and mitigated.
- [ ] No secrets, tokens or personal data in code, config, logs or test fixtures.
- [ ] External input is validated at the boundary by building value objects.
- [ ] Management operations are restricted to the owner.
- [ ] Azure access uses Managed Identity with least privilege.
- [ ] Any edit to `.github/workflows/` or `infra/` is stated in the summary.

## How it was tested

<!-- Commands run and their results, plus any manual checks. -->

- [ ] Tests were written first and seen to fail before the production code.
- [ ] `./mvnw verify` passes, with no test or quality gate disabled, skipped or weakened.
