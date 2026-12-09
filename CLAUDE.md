# CLAUDE.md

Notes for Claude Code when working in this repo. The current status and open items are in
[TeamCode/docs/claude_handoff.md](TeamCode/docs/claude_handoff.md). Read it first.

## Project

- FTC robot for the BIOBUZZ 2026–27 season. Working branch: `jmuraski/shooting`.
- Libraries: FTC SDK, Pedro Pathing 3.0.2, Ivy command library (`com.pedropathing.ivy:pedro:1.1.1`),
  Pedro AutoTune (web tuner at http://192.168.43.1:10158).
- **No SolversLib.** Use `DcMotorEx`, `Servo`, `Range.clip`, and Pedro's
  `com.pedropathing.controllers.PIDController`. Note: its `calculate(target, x)` takes the **error** as the second argument.
- Hood, gate and kicker servos are Axon Minis in Standard (positional) mode: `setPosition` only.

## Design docs (TeamCode/docs)

| Doc | What it is |
|---|---|
| `turret_shoot_command.md` | The shooting design: command trees, class/state/sequence diagrams, build guide (Tasks 1–10), Appendices A–C |
| `shooter_task_list.md` | Punch list T00–T19 with checkboxes, all assigned to Mollie |
| `potential_issues.md` | Known problems and fixes, in plain words (no code) |
| `limelight_setup.md` | Limelight pipelines (0 = blue, 1 = red), tag filtering |
| `tuning_guide.md` | How to use the tuning OpModes and the AutoTune shot-table tuner |

## Code conventions

- Subsystems keep their state in fields; `periodic()` does the work based on that state.
- Methods that return a command end in `Command` (e.g. `trackCommand()`, `homeCommand()`).
- Single-subsystem commands live on the subsystem. Commands that combine subsystems live in
  `ShootingCommandsFactory` as static methods using `Robot.getInstance()`.
- Each subsystem has `addTelemetry(Telemetry)`, called from `periodic()`. Keep it to 1–2 compact lines;
  the Driver Station screen is small.
- Ivy facts: `done` defaults to `() -> false`; `Commands.instant(...)` returns a `CommandBuilder`, so
  `instant(...).requiring(this)` works; Scheduler default is `ConflictBehavior.OVERRIDE`.
- Alliance comes from the OpMode (Blue/Red variants with an abstract `allianceColor()`).
- Turret: 0° = home = facing the back of the robot. Range -150°..150° (hard stops just outside), so the 60° straight
  ahead is unreachable; tracking a target there waits at the limit and never counts as aimed. A static `encoderZeroed` flag keeps
  the zero from Auto into TeleOp; deploying code or restarting the app resets it. No manual re-zero button.

## Working rules (from the team lead)

- **Don't commit or push** unless explicitly asked. Leave changes uncommitted.
- Ask rather than assume. If you disagree with a design or see a better one, say so instead of just accepting.
- The docs are for high-school students new to programming: plain words and pseudo code in the main docs;
  real code only in Appendix A of `turret_shoot_command.md`.
- Keep all docs consistent with each other and with the code. Use `<a name="x"></a>` for anchors (GitHub strips `id`).
- Task list checkboxes use `[X]`.

## Additional Considerations
- Work one step at a time from claude_handoff.md. For each step: explain what you'll change and why, wait for my OK, make only that change, show the diff, and stop. Don't start the next step until I say so.

