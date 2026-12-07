# Claude handoff: status as of 2026-12-06

This picks up from a long Claude chat that designed the shooter, wrote the docs in this folder, and wrote
the tuning OpModes. Claude Code now does the coding, one step at a time, on branch `jmuraski/claude-code-phase1`.
Standing rules and conventions are in [/CLAUDE.md](../../CLAUDE.md).

## 1. Bugs

### 1a. Shooter motor direction: fixed in code, check on the robot
`subsystems/Shooter.java` now uses `setDirection(REVERSE)` in the constructor and sends positive power in
`periodic()`. Before, the encoder read negative RPM, so `isFlywheelReady()` was never true and the gate
would never open.
- **Robot check:** the wheel spins the right way, and the RPM on telemetry is positive and near the target.

### 1b. Tuning OpModes: fixed in code, check on the robot
- `opmodes/FlywheelTuningOpMode.java` uses the same REVERSE as the Shooter, and power is limited to `0..1` again.
  **Robot check:** positive power spins the wheel the right way and the RPM reads positive. Then measure KS and KV.
- `opmodes/IntakeTuningOpMode.java`: comments and the name "Intake Tuning" are fixed. Its direction
  already matches `Intake.java`, which no longer reverses the motor (on purpose).
- `opmodes/ThatOneOpMode.java` (a quick test of the flywheel and intake together): the file name now matches the class,
  which had broken the build. The motors run only while the right trigger is held.

### 1c. Shooter and intake slower than expected at 100% power
The code sends exactly the power shown and nothing else writes those motors, so check the hardware:
battery voltage under load, motor gear ratio (also changes `FLYWHEEL_TICKS_PER_REV = 28`), friction,
a second motor on the same shaft that isn't powered (acts as a brake), and wiring.

## 2. Robot not driving: resolved
Driving works again (confirmed 2026-12-06). `opmodes/IvyDebugManualOpMode.java` is still available if it happens again.

## 3. Intake cleanup (suggested, not done)
- The bumper bindings in `globals/Robot.java` are turned on again (the `doVommit` typo is fixed). They use
  `toggleWhenPressed`, which can get out of sync (see `potential_issues.md`).
- Rename `doRunIntake/doVomit/doStop` to `...Command` names.
- Suggested design: an intake mode enum, with an instant command per button that switches the mode, and
  `periodic()` sets the power from the mode.

## 4. Placeholder constants (`globals/Constants.java`)
- `FLYWHEEL_KV = .8` should be about `0.0002` (power per RPM). Measure with Flywheel Tuning.
- `TURRET_TICKS_PER_DEG = 100` (now a `double`): measure it with Turret Calibration.
- `TURRET_KP = 0.01` is a starting value. Tune it with Turret Calibration.
- `HOOD_HOME`, `KICKER_ON_FLOOR`, `KICKER_STORED` are now `double`s but still made-up values. Measure with Servo Tuning.
- Turret presets LEFT = -90, RIGHT = 90: check the sign on the robot.

## 5. Code behind the docs: requirements on instant commands
The docs now say `instant(...).requiring(this)` works (it does). They also say the gate and shooter commands require
their subsystem, but the code doesn't yet: `Gate.openCommand()/closeCommand()` and
`Shooter.spinUpCommand()/idleCommand()` are plain `instant(...)`. Add `.requiring(this)` as its own step, then check
on the robot that the shoot and home sequences still run all the way through.

## 6. Next features
- T08 Limelight: code done (2026-12-06). Waiting on T05 camera setup for the Task 4 robot checks.
- T10 Turret: code done (2026-12-06). Next on the robot: T11 Turret Calibration (ticks per degree, limits,
  preset signs, KP). If `tx` turns out negative when the target is right, flip the sign in
  `Turret.updateTrackingTarget()`.
- T12 Shot table: code done (2026-12-06). Loads `assets/shot_table.json` (starts with no rows). Empty, missing or
  broken file = one shooting position from `SINGLE_SHOT_RPM` / `SINGLE_SHOT_HOOD`. `isLoadedOk()` became `isSingleShot()`.
- T14 ShootingCommandsFactory: code done (2026-12-06). `Robot.init` now loads the shot table (pulled forward from T15,
  because `aimShotCommand` needs it). Test it with T13's trigger binding.
- Turret range changed (2026-12-06): 0° = facing the back, limits -150..150 (hard stops just outside). Straight ahead
  is unreachable: tracking waits at the limit, shows OUT OF RANGE, and `isAimed()` stays false. No front preset.
- T13 Bindings + T15 button bindings: done (2026-12-06). Everything on the driver's gamepad for now: left trigger
  hold = shoot, release = home; dpad down/left/right = turret presets. Control list in Task 10.
- T15 wiring: code done (2026-12-06). Driver Station now lists Blue/Red TeleOp and Blue/Red Auto (the shared
  `IvyManualOpMode`/`IvyAutoOpMode` are abstract). `Robot.init` logs alliance, pipeline and shot table mode.
  Auto stub (2026-12-06): turret to `AUTO_TURRET_START_DEG`, shoot for `AUTO_SHOOT_SECONDS`, then park left/forward/left
  with Pedro + OTOS (`AUTO_USE_PEDRO = true`) or timers. All numbers made up; red may need mirroring.
  `Drive` gained `driveTimedCommand`, `followCommand(Path)` and `setPose`; the `driveForward` timer bug is fixed.
- Next: robot testing and tuning (T04 servos, T05 Limelight, flywheel KS/KV, T11 turret, T15 checks, then the
  shot table or SINGLE_SHOT values). Code leftovers: §5 requirements, Flywheel Tuning hold-RPM mode, intake mode
  enum, Hood.isAtTarget() has no real feedback. SolversLib is fully removed (2026-12-06).
- Flywheel Tuning: add a closed-loop "hold RPM" mode for tuning `FLYWHEEL_KP` (after 1a is checked on the robot).

## 7. Open decisions (see `shooter_task_list.md`)
- Goal AprilTag IDs and tag size.
- Hood servo setup details.
