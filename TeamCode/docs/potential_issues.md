# Potential Issues in `ftc-byte-biobuzz`

This is a list of problems found in the current robot code, sorted by how much trouble they cause. Each one names the file, explains the problem and why it matters, and describes how to fix it in words. Writing the code is up to you.

**How to use this list:** pick one issue and fix it. Test it on the robot, or at least make sure it builds. Then move to the next one. Don't try to fix everything at once.

---

<a name="part-1"></a>
## Part 1 – Bugs that stop things from working

<a name="issue-1"></a>
### 1. Button presses never do anything
**Where:** `Opmode/IvyManualOpMode.java`, and `controls/Bindings.java`

**Problem:** `Bindings` only checks the gamepad when someone calls `Bindings.update()`. The comment in `Bindings` even says to call it once per loop. But the TeleOp loop only calls `Scheduler.execute()` and never calls `Bindings.update()`.

**Why it matters:** Every `whenPressed`, `whenReleased`, `whileHeld` and `toggleWhenPressed` binding is silently ignored. Driving still works only because the drive command reads the sticks directly.

**How to fix:** Inside the `while (opModeIsActive())` loop, call `Bindings.update()` every time through, just *before* `Scheduler.execute()`. Do the same in any other OpMode that uses button bindings.

---

<a name="issue-1b"></a>
### 1b. Telemetry never shows anything
**Where:** `Opmode/IvyManualOpMode.java` and `Opmode/IvyAutoOpMode.java`

**Problem:** The subsystems call `telemetry.addData(...)`, but neither Ivy OpMode ever calls `telemetry.update()`. Telemetry only appears on the Driver Hub when `update()` is called.

**Why it matters:** You can't see any of the numbers you need for testing and tuning, like RPM, turret angle and `tx`/`ty`.

**How to fix:** Call `telemetry.update()` once per loop, after `Scheduler.execute()`.

---

<a name="issue-2"></a>
### 2. The flywheel target speed is never saved
**Where:** `subsystems/Shooter.java`, the `setRPM` method

**Problem:** The method ends with `RPM = targetRPM;`, which is backwards. It copies the old target (0) into the parameter instead of saving the new speed into the target.

**Why it matters:** `targetRPM` always stays 0. So `isFlywheelReady()` only says "ready" when the flywheel is **stopped**, which is the opposite of what we want. The gate would open before the wheel is spinning.

**How to fix:** Swap the two sides so the field `targetRPM` gets the value passed in. Remember the rule: the variable on the **left** of `=` is the one that changes.

---

<a name="issue-3"></a>
### 3. The flywheel speed math uses the wrong number
**Where:** `subsystems/Shooter.java`, and `linearDistance` and `time` in `globals/Constants.java`

**Problem:** `linearDistance = 28` has a comment calling it the flywheel's circumference. But 28 is exactly the number of encoder ticks per revolution of a bare goBILDA or REV motor. The motor's speed comes back in **ticks per second**, not distance per second.

**Why it matters:** Every RPM reading and every speed command will be off, so tuning the shot will be confusing.

**How to fix:**
- Rename the constant to something like `FLYWHEEL_TICKS_PER_REV` and check the real value for your motor, including any gearbox.
- To get RPM, take ticks per second, multiply by 60, and divide by ticks per rev.
- Rename `time` to something clear like `SECONDS_PER_MINUTE`, or just use 60 in the formula with a comment.
- The shoot command design doesn't use the motor's built-in velocity control. It runs the motor in plain power mode and works out the power itself (feedforward plus correction). That way you can see and tune every part of it. So you won't need to convert RPM back into a velocity command.

---

<a name="issue-3b"></a>
### 3b. The flywheel brakes when it stops
**Where:** `subsystems/Shooter.java`, the `stop` method

**Problem:** `stop()` sets the flywheel's **velocity** to 0. The motor's speed controller then actively fights to slow the wheel down.

**Why it matters:** Braking a heavy flywheel wastes battery and strains the motor and gears. It also throws away speed that would make the next shot spin up faster.

**How to fix:** Set the motor's zero-power behavior to **float**, and make "stop" mean **power 0**, not velocity 0. The wheel then coasts down on its own. The shoot command design goes further: an **idle speed** constant, where 0 means coast, and the flywheel's power is never allowed to go negative.

---

<a name="issue-4"></a>
### 4. The turret aims with the wrong Limelight angle
**Where:** `subsystems/Limelight.java`, the `getTargetOffset` method

**Problem:** It returns `ty`, which is how far **up or down** the target is. Turning the turret left and right needs `tx`, which is how far **left or right** the target is.

**Why it matters:** The turret will react to the target being high or low instead of left or right, so it will never center on it.

**How to fix:** Make two separate methods, one returning `tx` and one returning `ty`. Use `tx` for aiming. Use `ty` as the key into the shot lookup table. Record `ty` at each shooting spot, so there's no need to work out the real distance.

**Fixed (2026-12-06):** `getTargetOffset` is gone. The turret aims with `getTx()`, and the shot table uses `getFilteredTy()`.

---

<a name="issue-5"></a>
### 5. Turret homing doesn't work
**Where:** `subsystems/Turret.java`, the `goToHome` method

**Problem:** There are three separate problems here:
- It sets a "target position", but the motor is in plain power mode, so the target is ignored.
- It asks for power `2`, which gets cut down to the max power and has no direction logic. The turret just spins one way.
- It only runs once when called. The "am I there yet?" check happens one time, not every loop.

**Why it matters:** The turret will spin until something physically stops it, which could be the wires.

**How to fix:** Give the turret a **target angle**. Every loop, read the encoder, convert ticks to degrees, and use the PID controller to set the motor power that moves it toward the target. Homing then just means "set the target angle to 0".

---

<a name="issue-6"></a>
### 6. The turret's PID gains are zero
**Where:** `globals/Constants.java`, `TURRET_KP` and `TURRET_KD`

**Problem:** Both are `0.0`. A PID with zero gains always outputs zero.

**Why it matters:** The turret will never move on its own, and that's easy to mistake for a wiring problem.

**How to fix:** Start with a small `KP` and increase it until the turret moves to a target quickly without shaking. Add a little `KD` if it overshoots.

**Started (2026-12-06):** `TURRET_KP` is now 0.01, so the turret moves. Tune it with Turret Calibration.

---

<a name="issue-7"></a>
### 7. Gate open and closed are the same position
**Where:** `globals/Constants.java`, `GATE_OPEN` and `GATE_CLOSED`

**Problem:** Both are `0`, and the comment says not to run it.

**Why it matters:** The gate can't open or close, and a wrong value could drive the servo into the frame.

**How to fix:** Find the real positions by moving the servo slowly from a test OpMode and writing down the numbers. Do the same for `KICKER_ON_FLOOR`, `KICKER_STORED` and `HOOD_HOME`.

---

<a name="issue-8"></a>
### 8. Servo positions are stored as whole numbers
**Where:** `globals/Constants.java`, `HOOD_HOME`, `GATE_*` and `KICKER_*`

**Problem:** These are declared `int`. Servo positions are usually fractions between 0 and 1, like 0.35.

**Why it matters:** An `int` can only hold 0 or 1 in that range, so you can't set anything in between.

**How to fix:** Change them to `double`.

---

<a name="issue-9"></a>
### 9. The shooter parts are never created
**Where:** `globals/Robot.java`

**Problem:** `Robot.init` only creates the `Drive`. `Shooter`, `Turret`, `Gate`, `Limelight` and `Kicker` are never built, and no shooter-related periodic work is scheduled. (The shoot command design also adds a separate `Hood`.)

**Why it matters:** Any command that uses them will crash with a "null" error.

**How to fix:** Add a field for each one in `Robot` and create them in `init`. Schedule each subsystem's periodic command next to `drive.periodic()`. Also switch the Limelight pipeline to match `ALLIANCE_COLOR` (pipeline 0 is blue, 1 is red).

---

<a name="issue-9b"></a>
### 9b. The alliance color is fixed to blue
**Where:** `globals/Constants.java`, `ALLIANCE_COLOR`

**Problem:** `ALLIANCE_COLOR` is always `BLUE`, and nothing changes it.

**Why it matters:** The Limelight pipeline is chosen from the alliance color, and each pipeline only sees its own alliance's tags. On the red alliance, the robot would look for blue's tags and never lock on.

**How to fix:** Make a red and a blue version of each OpMode (TeleOp and auto). Each version sets `ALLIANCE_COLOR` before `Robot.init`, and `Robot.init` then switches the Limelight pipeline. Keep the logic in one shared class, so the red and blue versions only say which alliance they are. The shoot command design (Task 10) describes how.

---

<a name="issue-10"></a>
### 10. The auto drive timer starts too early
**Where:** `subsystems/Drive.java`, the `driveForward` method

**Problem:** The timer is created and reset when the command is **built**, not when it **starts running**.

**Why it matters:** In auto, the command is built during init. By the time you press start, the timer may already be past `driveTimeSeconds`, so the robot doesn't move at all, or moves for less time than you expect.

**How to fix:** Reset the timer inside the command's `setStart` step, so it starts counting when the command actually begins.

**Fixed (2026-12-06):** `driveForward` now uses the new `driveTimedCommand`, which resets its timer in `setStart`.

---

<a name="part-2"></a>
## Part 2 – Safety

<a name="issue-11"></a>
### 11. Nothing stops the turret from over-rotating
**Where:** `subsystems/Turret.java`

**Problem:** The turret is supposed to stay between **-150° and +150°** (0° = facing the back), but nothing in the code knows its angle or checks those limits.

**Why it matters:** Without limits, the turret can keep turning and rip out its own wires.

**How to fix:**
- Work out how many encoder ticks equal one degree of turret rotation, using the motor ticks and gear ratio.
- Reset the encoder to 0 while the turret is at home. The shoot command design explains when: always in auto, and in TeleOp only if nothing has zeroed it since the robot turned on. A static field keeps track of that between OpModes.
- Every loop, if the turret is at the low limit and the power would push it lower, set the power to 0. Do the same at the high limit.
- When picking a target angle, first turn it into -180° to 180°, then keep it inside -150° to 150°. The range is only 300°, so the 60° straight ahead can't be reached: wait at the nearest limit and don't shoot.

---

<a name="issue-12"></a>
### 12. The driver's right trigger already has a job
**Where:** `subsystems/Drive.java` and `controls/Bindings.java`

**Problem:** The driver's right trigger controls drive speed. If the shoot command also uses it, pressing it to shoot will also speed the robot up.

**How to fix:** Put shooting on a different control. We use the driver's **left** trigger (everything is on one controller for now). Add a method in `Bindings` that turns a trigger into a `Button` that counts as "pressed" when the trigger is past halfway.

---

<a name="part-3"></a>
## Part 3 – The `Button` toggle

**Where:** `controls/Button.java` (`toggleWhenPressed` and `update`), and `controls/Bindings.java`

The toggle logic itself is correct for a single, simple case. It starts "off", the first press runs the "on" action, and the second press runs the "off" action. But several things will make it behave differently than you expect.

### Will the current toggles work?

**Not right now.** The only toggles in the code are the intake ones in `Robot.bindCommands()`: right bumper toggles intake run/stop, and left bumper toggles vomit/stop. Both lines are commented out, and so is the whole `Intake` class, so no toggles are active.

If you uncomment them, this is what happens:

| Situation | Works? |
|---|---|
| As-is, without `Bindings.update()` in the loop (issue 13) | No, nothing fires |
| Pressing only the right bumper over and over | Yes: run, stop, run, stop |
| Pressing only the left bumper over and over | Yes: vomit, stop, vomit, stop |
| Switching between the two bumpers | **No.** They get out of step (issue 15) |
| One toggle's "off" stopping the other's "on" (issue 16) | Not a problem here, because the intake commands are instant |
| Same command object reused every press (issue 17) | Not a problem here, because the intake commands are instant |
| Two toggles on the same button (issue 14) | Not a problem here, because each bumper getter is called once |

**Checked:** the intake code writes `instant(...).requiring(this)`, and it builds. `instant(...)` returns a command builder, so `.requiring(...)` works on it just like on `Command.build()`.

<a name="issue-13"></a>
### 13. Toggles never fire because of issue 1
Until `Bindings.update()` is called every loop, no toggle will ever run. Fix issue 1 first, then test toggles.

<a name="issue-14"></a>
### 14. Each call to a `Bindings` getter makes a brand-new button
**Problem:** Every call like `getDriverRightBumper()` creates a **new** `Button` object, with its own memory of "last state" and "toggled".

**Why it matters:** If you call the same getter twice, you get two independent toggles on the same physical button. They can get out of step with each other, so one thinks it's on while the other thinks it's off.

**How to fix:** Create each button only once and reuse it. For example, store it in a field the first time it's asked for, and return the stored one after that. Or call each getter only once in `bindCommands` and chain all the bindings onto it.

<a name="issue-15"></a>
### 15. The toggle only remembers its own presses, not what the robot is actually doing
**Problem:** The toggle tracks "have I been pressed an odd or even number of times?" It doesn't know whether the intake is really running.

**Why it matters:** The commented-out intake bindings show the problem. The right bumper toggles intake run/stop and the left bumper toggles vomit/stop. Try this:
1. Press the right bumper. Intake runs, and the right toggle is now "on".
2. Press the left bumper. Intake vomits, and the left toggle is now "on".
3. Press the right bumper again, wanting to intake again. Its toggle thinks it's "on", so it runs **stop** instead.

The driver has to press it twice to get the intake running. The same happens if anything else stops the intake, like an auto-stop when it's full.

**How to fix (pick one):**
- **Toggle based on the subsystem's mode (recommended).** This is the same "subsystem with modes" pattern used for the turret and flywheel in the shoot command design:
  - The subsystem keeps its **mode** in an enum, such as `INTAKING / VOMITING / STOPPED`. Its periodic command sets the motor power for whatever mode it's in.
  - Each button gets **one instant command** that asks the subsystem "what mode are you in?" and picks the **next** mode. For example, the right bumper: if the mode is `INTAKING`, set it to `STOPPED`; otherwise set it to `INTAKING`. The left bumper does the same with `VOMITING`.
  - The button no longer needs its own on/off memory, so use `whenPressed`, not `toggleWhenPressed`.
  - Because the choice comes from the real mode, two buttons controlling the same mechanism can never get out of step, and neither can anything else that changes the mode, like an auto-stop when the intake is full.
- **Use separate buttons.** One button means "intake", another means "stop". There's no memory to get confused.
- **Use hold instead of toggle.** Run while held, stop when released.

With the first fix, intake → vomit → intake takes three presses, as the driver expects.

<a name="issue-15b"></a>
### 15b. Does giving the commands requirements and priorities fix the toggle?
A natural idea is to make the intake and vomit commands both require the intake subsystem, and give one a higher priority. **Part of that idea is good, and part of it makes things worse. Neither part fixes the toggle.**

**Why it doesn't fix the toggle:** The problem in issue 15 isn't two commands fighting over the motor. Each `Button` keeps its *own* on/off memory, flipped only by its own presses. Changing the commands doesn't change that memory. After intake → vomit → intake, the right bumper still thinks it's "on", so it still runs stop.

**Requiring the same subsystem: good, do it.** If either command ever runs continuously instead of finishing instantly, both requiring the intake lets Ivy end the old one when the new one starts, so they never fight over the motor. With **equal** priority (the default), the newest press always wins, which is what a driver expects.

**Giving one a higher priority: don't.** Ivy only uses priority when two commands want the same subsystem *at the same time*.
- With the current instant commands, they never overlap, so priority does nothing at all.
- With continuous commands, a lower-priority command **cannot** interrupt a higher-priority one. If vomit were higher, pressing intake while vomiting would be thrown away by default, and the driver's press would be ignored. You can tell Ivy to queue it instead, but then intake only starts once vomit finishes on its own, which a toggled command never does.

**Rule of thumb:** keep commands for the same mechanism at the **same priority**, all requiring that mechanism. Save higher priorities for things that truly must not be interrupted, like a safety stop or an auto routine that can't be cut short.

<a name="issue-16"></a>
### 16. "Toggle off" doesn't cancel the "on" command
**Problem:** On the second press, the toggle **schedules the "off" command**. It does not cancel the "on" command.

**Why it matters:** For quick one-shot commands (`instant`), like the intake ones, this is fine. But if the "on" command keeps running, it will only stop if the "off" command **requires the same subsystem**. Ivy then lets the new command take over and ends the old one. If either command forgets `.requiring(...)`, both will run at once and fight over the motor.

**How to fix:** Make sure every command that controls a motor or servo declares that subsystem with `.requiring(...)`. Or add a toggle version that cancels the "on" command on the second press instead of scheduling a second command.

<a name="issue-17"></a>
### 17. The same command object is scheduled again and again
**Problem:** The `Command` versions of `whenPressed`, `whenReleased` and `toggleWhenPressed` save **one** command object and schedule that same object every time.

**Why it matters:** This is fine for commands with no saved data. But if a command remembers something between runs (a timer, a counter), it may start with leftover values. Ivy's docs warn about this for class-based commands. Also, what happens when you schedule a command that is *already running* isn't spelled out in the docs.

**How to fix:** Reset any saved data in the command's start step. Or change `Button` to accept a "command maker" (a `Supplier<Command>`) and build a fresh command on each press.

<a name="issue-18"></a>
### 18. Smaller things to know
- `toggled` flips on **every** press, even if the button has no toggle bindings. That's harmless, but good to know when debugging.
- If a button is already held down when the OpMode starts, the first `update()` counts it as a new press.
- There's no `whileHeld` version for Ivy commands, only for plain code. Holding a button to run a command currently means pairing a `whenPressed` with a `whenReleased`.

---

<a name="part-4"></a>
## Part 4 – Clean-up and design

<a name="issue-19"></a>
### 19. SolversLib is still used, but the team has moved off it
**Where:** these files import SolversLib:
- **Subsystems:** `Shooter`, `Turret`, `Gate`, `Limelight`, `Intake`, `Kicker`, `Otos`
- **OpModes:** `DriverControlledOpMode`, `SimpleAutoOpMode`
- **Commands:** `DriveForwardCommand`, `DriverControlCommand`, `IntakeCommand`
- **Build file:** `build.dependencies.gradle`, which includes `org.solverslib:core` and `org.solverslib:pedroPathing`

**Problem:** The team now uses **Ivy** for commands, the **FTC SDK's own classes** for motors and servos, and **Pedro Pathing's** `PIDController`. SolversLib is a different library with its own command scheduler and hardware wrappers. `SubsystemBase` even belongs to a scheduler that never runs.

**Why it matters:** Mixing libraries confuses new readers ("which scheduler runs this?"), and the same job gets done two different ways in different files.

**How to fix:**
- Replace each SolversLib class with its replacement:

  | SolversLib | Replace with |
  |---|---|
  | `MotorEx`, `Motor` | `DcMotorEx` / `DcMotor` from the FTC SDK |
  | `ServoEx` | `Servo` from the FTC SDK |
  | `PIDController` | Pedro Pathing's `PIDController` (`com.pedropathing.controllers`). Note that its `calculate` takes the target and the **error**. |
  | `MathUtils.clamp` | `Range.clip` from the FTC SDK |
  | `SubsystemBase` | Nothing: subsystems are plain classes |
  | `CommandBase`, `InstantCommand`, `CommandOpMode` | Ivy commands (`Command.build()`, `instant(...)`) and the Ivy OpModes |
  | `GamepadEx` | The `Bindings` / `Button` classes, or the plain gamepad |
  | `TelemetryData` | `Robot.getInstance().telemetry` |

  The shoot command design has a table of the replacement calls (Build guide, "Hardware classes").
- The shooter classes are replaced as part of their tasks. Do `Intake`, `Kicker` and `Otos` the same way.
- **Delete the legacy SolversLib OpModes and commands** instead of converting them.
- **Last:** once nothing imports SolversLib, remove the two `org.solverslib` lines from `build.dependencies.gradle` and check the project still builds. If you do this earlier, the build breaks until every file is converted.

**Fixed (2026-12-06):** nothing imports SolversLib any more, and it's removed from `build.dependencies.gradle`. `Kicker` uses a plain `Servo`; `Otos` and `DriveForwardCommand` were empty and deleted.

---

<a name="issue-20"></a>
### 20. The hood lives inside the turret
**Where:** `subsystems/Turret.java`

**Problem:** The hood servo is part of the `Turret` class, but it's a separate mechanism.

**Why it matters:** Commands claim parts with `.requiring(...)`. If the hood and turret are one object, a command that only moves the hood also blocks anything that aims the turret.

**How to fix:** Move the hood into its own `Hood` class with set-position and go-home methods.

<a name="issue-21"></a>
### 21. The turret creates its own Limelight
**Where:** `subsystems/Turret.java` constructor

**Problem:** `Turret` builds its own `Limelight`, and the constructor calls `start()`. If `Robot` also creates a `Limelight`, there will be two objects talking to the same camera.

**How to fix:** Create the `Limelight` once in `Robot` and pass it to anything that needs it.

<a name="issue-22"></a>
### 22. Unclear names and comments
- `lastAppliedPower` and `isLockedOn()` have comments saying "I have no idea what this does". Ask the person who wrote them, or replace them with a clear comment once you work it out. Code comments should explain *why*, so the next student isn't stuck.
- `linearDistance` and `time` don't describe what they are (see issue 3).
- Several numbers are marked "made up". Keep a short list of which constants still need real values, so nobody runs the robot with a fake number.
