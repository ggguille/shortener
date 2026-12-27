# CLAUDE.md - shortener

## How we work
- **What and why**: OpenSpec. Every feature starts with `/openspec-propose`; the change folder in
  `openspec/changes/<name>/` is the source of truth until it is archived.
- **How**: Superpowers. Turn the OpenSpec `tasks.md` into a plan with `writing-plans`, then execute
  with `subagent-driven-development` in a git worktree. `test-driven-development` is mandatory:
  no production code without a failing test first.
- **Architecture**: always follow `.claude/skills/ddd-fcis/SKILL.md` (DDD + functional core /
  imperative shell). The ArchUnit test is the referee.
- **Close**: `requesting-code-review` with the ddd-fcis checklist, `/openspec-verify-change`, open the PR,
  and archive the change after merge.

## Commands
- Build and all checks: `./mvnw verify`
- Tests of one context: `./mvnw -q test -Dtest='com.ggguille.shortener.links.**'`
- Run locally: `./mvnw package && quarkus run` (Azurite running in Docker). `quarkus dev` does not work with Azure Functions.

## Limits
- Never merge, never push to `main`, never edit `.github/workflows/` or `infra/` without saying so in the PR.
- Never disable, skip or weaken a test, a quality gate or the ArchUnit rules to get green.
- If a spec is ambiguous, ask instead of guessing.
- No secrets, tokens or personal data in code, config, logs or test fixtures.
