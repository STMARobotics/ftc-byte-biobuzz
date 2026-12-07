# Claude handoff: status as of 2026-12-06

This picks up from a long Claude chat that designed the shooter, wrote the docs in this folder, and wrote
the tuning OpModes. Everything from that chat is committed on `jmuraski/shooting` (latest: `834eb60`).
Standing rules and conventions are in [/CLAUDE.md](../../CLAUDE.md).

## 1. Open bugs (found, not yet fixed)

### 1a. Shooter motor direction (blocks shooting)
`subsystems/Shooter.java`
- Line 30: `this.flywheelMotor.getDirection().inverted();` does nothing. It reads the direction and throws the result away.
- Line 80: `this.flywheelMotor.setPower(-power);` was added as a workaround. The wheel spins the right way,
  but the encoder now reads **negative** RPM, so `getCurrentRPMs()` never reaches the target and
  `isFlywheelReady()` is never true. The gate will never open in the shoot command.
- **Fix:** `flywheelMotor.setDirection(DcMotorSimple.Direction.REVERSE);` in the constructor, and
  `setPower(power)` (positive) in `periodic()`. Confirm on the robot that RPM reads positive.

### 1b. Tuning OpModes don't match the subsystems' direction
- `opmodes/FlywheelTuningOpMode.java`: no `setDirection`. Add the same REVERSE as the Shooter fix, then put
  the power clip back to `0..1` (it was changed to `-1..1` as a workaround).
- `opmodes/IntakeTuningOpMode.java`: no `setDirection`, but `Intake.java` line 21 uses REVERSE, so the
  tuner spins the opposite way from the real intake. Add `setDirection(REVERSE)`.
- IntakeTuningOpMode tidy-up: header comment still describes the flywheel; comment says "coast" next to
  `BRAKE`; "never negative" comment next to a `-1..1` clip; unused `RPM_SMOOTHING`; OpMode name is
  lowercase ("intake Tuning").

### 1c. Shooter and intake slower than expected at 100% power
The code sends exactly the power shown and nothing else writes those motors, so after 1a/1b check the hardware:
battery voltage under load, motor gear ratio (also changes `FLYWHEEL_TICKS_PER_REV = 28`), friction,
a second motor on the same shaft that isn't powered (acts as a brake), and wiring.

## 2. Robot not driving (waiting on test results)
After a push the robot showed telemetry but didn't drive. Last known working: merge of PR #6 (`d754e74`).
Drive, Bindings, Button and the build files look unchanged since then. `opmodes/IvyDebugManualOpMode.java`
was made to show loop count, raw gamepad values, `Bindings` values, drive inputs and motor powers.
Next steps: run it and see where the numbers stop changing; check gamepad assignment (Start+A);
if needed, disable the new subsystems one at a time.

## 3. Intake cleanup (suggested, not done)
- Rename `doRunIntake/doVomit/doStop` to `...Command` names.
- `globals/Robot.java` lines 78–79 (commented out) use `doVommit` (typo) and `toggleWhenPressed`, which can
  get out of sync (see `potential_issues.md`). Suggested design: an intake mode enum, with an instant
  command per button that switches the mode, and `periodic()` sets the power from the mode.

## 4. Placeholder constants (`globals/Constants.java`)
- `FLYWHEEL_KV = .8` should be about `0.0002` (power per RPM). Measure with Flywheel Tuning.
- `TURRET_TICKS_PER_DEG = 100` is an `int`; make it a `double` and measure it.
- `HOOD_HOME`, `KICKER_ON_FLOOR`, `KICKER_STORED` are `int`s with made-up values; servo positions are
  `double`s from 0 to 1. Measure with Servo Tuning.
- Turret presets LEFT = -90, RIGHT = 90: check the sign on the robot.

## 5. Doc fixes still owed
- `turret_shoot_command.md` line ~705 and ~818, and `potential_issues.md` line ~227, say `instant(...)`
  can't take `.requiring(...)`. It can (it returns a `CommandBuilder`). Update the text; the gate's
  open/close commands could then require the gate.

## 6. Next features
- Flywheel Tuning: add a closed-loop "hold RPM" mode for tuning `FLYWHEEL_KP` (after 1a is fixed).

## 7. Open decisions (see `shooter_task_list.md`)
- Goal AprilTag IDs and tag size.
- Hood servo setup details.
