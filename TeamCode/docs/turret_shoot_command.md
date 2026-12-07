# Turret Shoot Command – Design for `ftc-byte-biobuzz`

Design for the turret shooter's commands, fitted to the current code in `STMARobotics/ftc-byte-biobuzz`. It uses Ivy (`com.pedropathing.ivy:pedro:1.1.1`) for commands, the FTC SDK's own hardware classes (`DcMotorEx`, `Servo`) for motors and servos, Pedro Pathing's `PIDController` for PID control, a `Robot` singleton, and the team's `Bindings` / `Button` classes. **SolversLib is no longer used** (see [Hardware classes](#hardware-classes)).

<a name="what-it-does"></a>
**What it does:**
- **While the driver holds the left trigger**, the robot spins up the flywheel and the turret looks for the target with the Limelight. Once it sees the target, it locks on and sets flywheel speed and hood angle from a lookup table. When everything is ready, it opens the gate. The gate stays open, so the balls shoot one after another.
- **When the trigger is released**, the gate closes, the flywheel drops to idle, and the hood and turret go home.
- **The driver's dpad** (down, left, right) turns the turret to face backward, left or right (relative to the robot), so the target comes into the camera's view. The turret can't face straight forward (see `TURRET_MAX_DEG`). It doesn't search on its own.
- **In autonomous**, the same commands are scheduled by the auto routine instead of a button.

---

<a name="fits"></a>
## 1. How this fits the existing code

| Design piece | Where it lives |
|---|---|
| Flywheel | `subsystems/Shooter.java` – holds a target RPM |
| Turret | `subsystems/Turret.java` – has two **modes** (hold, track). It is given the Limelight. |
| Hood | `subsystems/Hood.java` – its own class, moved out of `Turret`. Servo details are stubbed for now. |
| Limelight | `subsystems/Limelight.java` – picks which tag to use (the closest), and keeps a smoothed `ty` |
| Gate | `subsystems/Gate.java` |
| Limelight `ty` → RPM and hood | `shooting/ShotTable.java` (new), loading `TeamCode/src/main/assets/shot_table.json` |
| Filling in the shot table | A shot tuner in Pedro's AutoTune web page, generated with AI (see [Appendix C](#appendix-c)) |
| Commands that use one subsystem | Methods on that subsystem, e.g. `gate.openCommand()`, `turret.trackCommand()` |
| Commands that combine subsystems | `commands/ShootingCommandsFactory.java` (factory class) |
| Trigger and dpad bindings | `globals/Robot.java`, using `controls/Bindings` + `Button` |
| Checking the turret angle and limits | `Opmode/TurretCalibrationOpMode.java` (new) |
| Auto use | Auto OpModes schedule commands from `ShootingCommandsFactory` directly |

**Conventions this design follows:**

- **Commands are made with `Command.build()` or Ivy's helpers, not by writing classes that implement `Command`.** The Ivy docs recommend this, and save command classes for commands that must remember changing data. The old command classes in `commands/` are legacy and will be deleted.
- **A command that uses one subsystem is a method on that subsystem**, returned with `.requiring(this)`, like `drive.driveForward()` today.
- **Commands that combine several subsystems are made by static methods in a factory class**, `commands/ShootingCommandsFactory`. It *makes* commands but isn't one, so its name ends in "Factory", not "Command". Its methods get the parts they need from `Robot.getInstance()`.
- **`Robot` only creates the parts and binds buttons.** No command logic goes there.
- **No SolversLib.** Motors and servos use the FTC SDK's classes, and PID control uses Pedro Pathing's `PIDController`. See [Hardware classes](#hardware-classes).
- **Naming rule:** a method that **does** something right now is a verb, like `open()`. A method that **returns a command** to do it later ends in `Command`, like `openCommand()`.
- **Everything is on the driver's gamepad for now** (one controller). Shooting is on the driver's **left** trigger, because the right trigger already controls drive speed. The full control list is in [Task 10](#task-10).

Problems in the current code, and how to fix them, are in a separate doc: `potential_issues.md`. Setting up the Limelight camera itself (pipelines, tag filters, crosshair) is covered in `limelight_setup.md`. How to use the tuning OpModes is in `tuning_guide.md`. **Appendix A** has example code for the patterns used here, **Appendix B** walks through what happens loop by loop, and **Appendix C** is a prompt for generating the shot tuner with AI.

---

<a name="key-ideas"></a>
## 2. Key ideas

<a name="key-ideas-state"></a>
### 2.1 Subsystems remember what they're doing; periodic does the work

Each subsystem stores **what it's supposed to be doing** in a field. Commands only change that field. The subsystem's **periodic** command runs every loop and drives the hardware to match.

- **Flywheel:** the field is just a number, `targetRPM`. Shooting sets it to a speed. Idling sets it to `FLYWHEEL_IDLE_RPM`, where 0 means coast. Periodic powers the motor to reach it.
- **Turret:** two fields, a **mode** (an enum) and a **target angle**.
  - `HOLD`: go to the target angle and stay there. Going home is just holding at 0°.
  - `TRACK`: whenever a **new** camera frame shows the target, move the target angle onto it. Otherwise stay where you are.

Why this works well:
- All the motor control lives in one place, so safety rules like the turret's angle limits apply **no matter what the turret is doing**.
- Any command, in TeleOp or auto, can use tracking just by setting the mode.
- Questions like "is the turret locked on?" have a natural home on the subsystem.

<a name="key-ideas-commands"></a>
### 2.2 Three kinds of commands

| Kind | What it does | Examples | Use it for |
|---|---|---|---|
| **Set-state command** | Changes what the subsystem is doing. The change **stays** after the command finishes. Usually instant. Some also wait until the subsystem arrives. | `shooter.spinUpCommand()`, `shooter.idleCommand()`, `turret.turnToCommand(deg)`, `turret.homeCommand()`, `gate.closeCommand()` | Things that should stick: going home, toggles |
| **While-running command** | Changes the subsystem when it **starts**, and changes it back in its **end** step. | `turret.trackCommand()` | Hold-to-do actions, so the change can't outlive the command |
| **Setting command** | Changes a value the subsystem uses, **without** taking control of it. Has **no** requirement. | `turret.presetCommand(deg)` | Adjusting something that may already be running |

**Why the preset has no requirement:** if `presetCommand` required the turret, pressing the dpad while shooting would interrupt `trackCommand` and stop tracking.

**Toggles use set-state commands.** A toggle is one instant command that asks the subsystem "what are you doing?" and moves it to the **next** state. The choice comes from the subsystem's real state, not from how many times a button was pressed. That way two buttons controlling the same mechanism can never get out of sync.

<a name="key-ideas-end"></a>
### 2.3 How a command ends

Ivy runs a command's **end** step in three situations:

1. **It finishes:** its **done** step returns true.
2. **It's cancelled:** something calls `cancel()` on it.
3. **It's interrupted:** a new command that requires the same subsystem is scheduled and takes over.

<a name="key-ideas-trigger"></a>
### 2.4 How the trigger starts and stops shooting

- **Trigger pressed:** cancel `home` (in case it's still running), then schedule `shoot`.
- **Trigger released:** cancel `shoot`, then schedule `home`.

Cancelling `shoot` should stop every command inside it, and `turret.trackCommand()` should then run its **end** step and set the turret back to `HOLD`. Ivy's docs don't spell out how a cancelled group treats the commands inside it, so test this (Task 10 has a check).

**Cleanup never depends on `end` alone.** `home` is built only from **set-state** commands, and it explicitly sets every part: gate closed, flywheel idle, hood home, turret home. So even if an `end` step were missed, `home` puts everything right. The `end` steps are a safety net for other ways a command can stop, like auto or another command taking over.

<a name="key-ideas-aiming"></a>
### 2.5 How the turret aims

- **When tracking starts, the turret stays where it is.** If the target is already in view, it locks on straight away. If not, it waits. The driver uses the dpad to turn it toward the target, or in auto the routine turns it first.
- **Each camera frame is used only once.** The camera updates at a different rate than the robot loop, so the same `tx` reading can show up for two or three loops. Each Limelight result has a **timestamp**. The turret remembers the timestamp of the last frame it used and ignores repeats. Without this, it would add the same `tx` two or three times and overshoot.
- **If the target disappears, the turret stays at its last aim.** That's where the target most likely still is. If the target was only blocked for a moment, the turret is already pointing at it when it comes back.
- **If the camera sees more than one tag, it uses the closest one.** Each alliance has its own Limelight pipeline, which only reports that alliance's tags (see `limelight_setup.md`). If more than one of those is in view, the Limelight class picks the closest, meaning the one that looks **biggest** in the image. Once it has picked a tag, it **sticks with it** while it's in view, unless another tag looks clearly bigger (`TAG_SWITCH_AREA_RATIO`). That stops the turret flicking between two tags that are about the same distance away.
- **"Locked"** means a frame showed the target within the last `LOST_TIMEOUT_S` seconds. That stops the lock flickering when the camera misses a frame or two.

Automatic searching (sweeping back and forth to find the target) is listed in **Later improvements** (section 9), in case drivers find the presets aren't enough.

---

<a name="command-trees"></a>
## 3. Command trees

Commands are combined with Ivy's groups:

- **sequential(...)**: runs its commands **one after another**. Each must finish before the next starts.
- **parallel(...)**: runs its commands **at the same time**. It finishes when *all* of them finish.
- **race(...)**: runs its commands at the same time, and stops them **all** as soon as **one** finishes.

<a name="shoot-tree"></a>
### 3.1 The shoot tree (trigger held)

```mermaid
flowchart TD
    S["shoot<br/><b>sequential</b>"]
    S --> P0["1. <b>parallel</b>"]
    P0 --> GC["gate.closeCommand<br/><i>set-state, instant</i>"]
    P0 --> SU["shooter.spinUpCommand<br/><i>set-state, instant</i><br/>target = MIN_LAUNCH_RPM"]
    S --> P1["2. then <b>parallel</b>"]
    P1 --> T["turret.trackCommand<br/><i>while-running</i><br/>TRACK until cancelled"]
    P1 --> AIM["aimShotCommand<br/><i>every loop</i><br/>when locked: table lookup → RPM and hood"]
    P1 --> F["createFeedBallsCommand<br/><b>sequential</b>"]
    F --> R["wait until ready to fire"]
    F --> O["gate.openCommand<br/>(gate stays open)"]
```

How it maps to the shooting steps:

| Step | What happens | Where |
|---|---|---|
| 1. Start flywheel at minimum speed | Flywheel target = `MIN_LAUNCH_RPM` | `shooter.spinUpCommand()` |
| 2. Find the target | Turret goes to `TRACK` and looks where it's pointing. The driver can turn it with the dpad. | `turret.trackCommand()` + turret periodic |
| 3. Lock on | Turret follows `tx` from each new frame; `isLocked()` becomes true | turret periodic |
| 4. Set flywheel speed for the distance | Flywheel target = table speed | `aimShotCommand` |
| 5. Set hood for the distance | Hood moves to the table position | `aimShotCommand` |
| 6. Wait until ready | Wait for turret aimed, flywheel at speed, hood in place | `createFeedBallsCommand` |
| 7. Open gate | Gate opens | `createFeedBallsCommand` |
| 8. Shoot | The gate **stays open** and balls feed one after another. `aimShotCommand` keeps adjusting speed and hood. | – |
| 9. On release: stop and go home | See the home tree | `home` |

`createFeedBallsCommand` finishes once the gate is open. The rest of the tree keeps running until the trigger is released. Closing the gate between shots is a possible later improvement (section 9).

<a name="home-tree"></a>
### 3.2 The home tree (trigger released)

```mermaid
flowchart TD
    H["home<br/><b>sequential</b>"]
    H --> CG["1. gate.closeCommand<br/><i>set-state, instant</i>"]
    H --> P["2. then <b>parallel</b>"]
    P --> SI["shooter.idleCommand<br/><i>set-state, instant</i><br/>target = FLYWHEEL_IDLE_RPM (0 = coast)"]
    P --> HH["hood.homeCommand<br/><i>finishes when hood is home</i>"]
    P --> TH["turret.homeCommand<br/><i>set-state, finishes when turret is home</i>"]
```

The gate closes **first**, so no ball feeds while things move. Then the flywheel, hood and turret go home together.

**Why does `shoot` also close the gate, if `home` already did?** After a normal release it's already closed, and closing a closed gate just sends the same position again, which is harmless. It keeps `shoot` safe on its own, without depending on what ran before it. For example, an auto routine might have opened the gate for something else, or a test OpMode might schedule `shoot` without `home`.

<a name="auto"></a>
### 3.3 Auto

In auto there's no trigger or driver, so the routine does two things the driver would do:

1. **Turns the turret toward where the target will be** before shooting, with `turret.turnToCommand(angle)`. The robot's position on the path is known, so the angle is too.
2. **Limits how long it shoots**, with `autoShootCommand(seconds)`:

```mermaid
flowchart TD
    A["autoShootCommand(seconds)<br/><b>sequential</b>"]
    A --> RC["1. <b>race</b>"]
    RC --> SH["shoot"]
    RC --> W["waitMs(seconds)"]
    A --> HM["2. then home"]
```

The `race` runs `shoot` until the timer runs out, then stops it. `home` then puts everything away. A typical auto step looks like: drive to a spot, `turret.turnToCommand(angle)`, `autoShootCommand(3)`, drive on.

<a name="all-commands"></a>
### 3.4 All the commands

| Command | Lives in | Kind | Finishes when | Requires |
|---|---|---|---|---|
| `openCommand`, `closeCommand` | `Gate` | set-state, instant | right away | gate |
| `homeCommand` | `Hood` | set-state, waits | hood is at target | hood |
| `spinUpCommand` | `Shooter` | set-state, instant | right away | shooter |
| `idleCommand` | `Shooter` | set-state, instant | right away | shooter |
| `trackCommand` | `Turret` | while-running | cancelled (end → `HOLD`) | turret |
| `turnToCommand(deg)` | `Turret` | set-state, waits | turret is at that angle | turret |
| `homeCommand` | `Turret` | set-state, waits | turret is at home (it's `turnToCommand(TURRET_HOME)`) | turret |
| `presetCommand(deg)` | `Turret` | setting, instant | right away | **none** (see 2.2) |
| `aimShotCommand` | `ShootingCommandsFactory` | runs every loop | cancelled | shooter, hood |
| `createFeedBallsCommand` | `ShootingCommandsFactory` | sequential | gate is open | – (its gate command requires the gate) |
| `shootCommand()`, `homeCommand()` (the `shoot` and `home` trees) | `ShootingCommandsFactory` | groups | `shoot`: cancelled. `home`: when all parts are home. | – (the commands inside them do) |
| `autoShootCommand(seconds)` | `ShootingCommandsFactory` | group | time is up and everything is home | – |

Commands that run **at the same time** inside a tree never require the same part, so they never knock each other out.

<a name="auto-to-teleop"></a>
### 3.5 Getting from auto to TeleOp

The turret's angle comes from its motor encoder, so the code needs to know which encoder count means "home". That's set by **resetting the encoder to 0 while the turret is at home**.

The hub keeps encoder counts from one OpMode to the next, as long as nothing resets them and the robot stays powered. So the turret only needs zeroing **once** after the robot app starts. After that, every OpMode can trust the count, even if the turret was left pointing somewhere else.

**How the code knows whether it's already zeroed:** the `Turret` class has a **static** true/false field, `encoderZeroed`. A static field belongs to the class, not to one object, so it keeps its value from one OpMode to the next until the robot app restarts.

This means TeleOp doesn't need to know whether **auto** ran, only whether **anything** has zeroed the turret since the app started:

| Situation | `encoderZeroed` when TeleOp starts | What TeleOp does |
|---|---|---|
| Match: auto, then TeleOp | true (auto set it) | Keeps the count |
| Practice: TeleOp first | false | Zeroes the encoder. **The turret must be at home.** |
| Practice: TeleOp again, without restarting | true | Keeps the count, even if the turret was left turned |
| Right after deploying new code, or restarting the robot app | false | Zeroes the encoder. **The turret must be at home.** |

**Watch out for the last row.** Deploying code from Android Studio restarts the robot app **without** turning off the hub. The flag goes back to false, but the turret may still be turned from the last test. **After deploying code or restarting the app, put the turret back at home before running any OpMode.**

**If the turret's zero is ever wrong** (for example, it was forgotten after a deploy, or the turret was knocked), there's no re-zero button. Instead:
1. Stop the OpMode.
2. Turn the turret back to home by hand.
3. **Restart the robot app** (Driver Station menu → *Restart Robot*), or turn the robot off and on.
4. Start the OpMode again.

Step 3 matters. Just stopping and starting the OpMode isn't enough, because `encoderZeroed` is still true and TeleOp would keep the wrong count. Restarting the app sets it back to false, so the next OpMode zeroes the turret at home.

**The rules:**
- **Auto always zeroes the turret.** At match setup the turret is placed at home, so this is the most reliable moment to set it.
- **TeleOp only zeroes the turret if `encoderZeroed` is false.**
- **Every auto should still end with `home`**, or with `autoShootCommand`, which ends with `home`, so TeleOp starts with the turret in a known place. If auto runs out of time before the turret gets home, nothing breaks: TeleOp keeps the count, so the angle is still right.
- **When a turret object is created, it holds wherever it currently is.** It doesn't swing to home on its own when an OpMode starts.

---

<a name="class-diagram"></a>
## 4. Class Diagrams

Two diagrams: the robot code itself (4.1), and the OpModes and tuning tools that use it (4.2).

How to read them:
- `+` is public and `-` is private.
- An **underlined** name is **static**: it belongs to the class, not to one object. (In the diagram's source text, these end in `$`.)
- An *italic* method is **abstract**: the class doesn't fill it in, and the classes that extend it must. (In the source text, these end in `*`.)
- `#` means protected: the class and the classes that extend it can use it.
- A method with the same name as its class is a **constructor**.
- A solid line with a diamond means "is made and owned by". A dashed arrow means "uses".
- A hollow-headed arrow means "extends" (is a kind of).

<a name="class-diagram-robot"></a>
### 4.1 Robot code

```mermaid
classDiagram
    direction LR

    class Command {
        <<Ivy interface>>
        +start()
        +execute()
        +done() boolean
        +end(EndCondition)
    }

    class Robot {
        <<singleton>>
        +Drive drive
        +Shooter shooter
        +Turret turret
        +Hood hood
        +Limelight limelight
        +Gate gate
        +ShotTable shotTable
        +getInstance()$ Robot
        +init(OpMode)
        +bindCommands()
    }

    class Bindings {
        <<static>>
        +update()$
        +getDriverLeftTriggerButton()$ Button
        +getDriverDpadDown()$ Button
        +getDriverDpadLeft()$ Button
        +getDriverDpadRight()$ Button
    }

    class ShootingCommandsFactory {
        <<static factory>>
        +aimShotCommand()$ Command
        +createFeedBallsCommand()$ Command
        +shootCommand()$ Command
        +homeCommand()$ Command
        +autoShootCommand(seconds)$ Command
        +readyToFire()$ boolean
    }

    class Shooter {
        -DcMotorEx flywheelMotor
        -VoltageSensor battery
        -double targetRPM
        +Shooter(HardwareMap)
        +setRPM(rpm)
        +idle()
        +stop()
        +getCurrentRPMs() double
        +isFlywheelReady() boolean
        +spinUpCommand() Command
        +idleCommand() Command
        +periodic() Command
    }

    class TurretMode {
        <<enumeration>>
        HOLD
        TRACK
    }

    class Turret {
        -boolean encoderZeroed$
        -DcMotorEx turretMotor
        -PIDController pid
        -Limelight limelight
        -TurretMode mode
        -double targetDeg
        -double lastFrameTime
        -boolean seenTarget
        -ElapsedTime sinceSeen
        +Turret(HardwareMap, Limelight)
        +setTargetAngle(deg)
        +hold()
        +startTracking()
        +usePreset(deg)
        +getMode() TurretMode
        +getAngleDeg() double
        +getTargetDeg() double
        +atTarget() boolean
        +isLocked() boolean
        +isAimed() boolean
        +isInRange() boolean
        +wrap(deg) double
        +limit(deg) double
        -updateTrackingTarget()
        +trackCommand() Command
        +turnToCommand(deg) Command
        +homeCommand() Command
        +presetCommand(deg) Command
        +periodic() Command
    }

    class Hood {
        -Servo hoodServo
        -double targetPos
        +Hood(HardwareMap)
        +setPosition(pos)
        +hoodToHome()
        +isAtTarget() boolean
        +homeCommand() Command
        +periodic() Command
    }

    class Limelight {
        -Limelight3A limelight
        -int expectedPipeline
        -boolean hasTarget
        -int tagId
        -double tx
        -double ty
        -double area
        -double frameTime
        -double filteredTy
        -boolean hasTy
        -ElapsedTime sinceSeen
        +Limelight(HardwareMap)
        +pipelineSwitcher(int)
        +hasValidTarget() boolean
        +getTagId() int
        +getTx() double
        +getTy() double
        +getFrameTime() double
        +getFilteredTy() double
        -pickTag(tags)
        +periodic() Command
    }

    class Gate {
        -Servo gate
        -boolean open
        +Gate(HardwareMap)
        +open()
        +close()
        +isOpen() boolean
        +openCommand() Command
        +closeCommand() Command
        +periodic() Command
    }

    class ShotTable {
        -TreeMap table
        -boolean singleShot
        +ShotTable(jsonText)
        +fromAsset(HardwareMap)$ ShotTable
        +isSingleShot() boolean
        +size() int
        +getMinRpms() double
        +fetchShotParams(ty) ShotParams
    }

    class ShotParams {
        <<public static>>
        +double rpm
        +double hood
        +ShotParams(rpm, hood)
    }

    Robot *-- Shooter
    Robot *-- Turret
    Robot *-- Hood
    Robot *-- Limelight
    Robot *-- Gate
    Robot *-- ShotTable
    Robot ..> Bindings : binds the trigger and dpad
    Robot ..> ShootingCommandsFactory : shootCommand(), homeCommand()
    Turret --> Limelight : given in constructor, reads tx and frame time
    Turret --> TurretMode
    ShotTable --> ShotParams
    ShootingCommandsFactory ..> Robot : Robot.getInstance()
    ShootingCommandsFactory ..> Command : builds
```

`Robot` makes and owns one of each part. The Limelight is made **first**, so the same one can be handed to the turret.

<a name="class-diagram-opmodes"></a>
### 4.2 OpModes and tuning tools

```mermaid
classDiagram
    direction TB

    class LinearOpMode {
        <<FTC SDK>>
        +runOpMode()
    }

    class IvyManualOpMode {
        <<abstract, shared TeleOp>>
        +runOpMode()
        #allianceColor()* AllianceColor
    }
    class BlueTeleOp {
        #allianceColor() AllianceColor
    }
    class RedTeleOp {
        #allianceColor() AllianceColor
    }

    class IvyAutoOpMode {
        <<abstract, shared auto>>
        +runOpMode()
        #allianceColor()* AllianceColor
    }
    class BlueAuto {
        #allianceColor() AllianceColor
    }
    class RedAuto {
        #allianceColor() AllianceColor
    }

    class TurretCalibrationOpMode {
        +runOpMode()
    }
    class ServoTuningOpMode {
        +runOpMode()
    }
    class FlywheelTuningOpMode {
        +runOpMode()
    }

    class Procedure {
        <<Pedro AutoTune>>
        +run()
    }
    class TuningOpMode~T~ {
        <<Pedro AutoTune>>
        #runTuningOpMode() T
    }
    class ShotTableTuner {
        <<generated with AI>>
        +run()
    }
    class TestShotOpMode {
        <<generated with AI>>
        #runTuningOpMode() Double
    }

    LinearOpMode <|-- IvyManualOpMode
    LinearOpMode <|-- IvyAutoOpMode
    LinearOpMode <|-- TurretCalibrationOpMode
    LinearOpMode <|-- ServoTuningOpMode
    LinearOpMode <|-- FlywheelTuningOpMode
    LinearOpMode <|-- TuningOpMode
    IvyManualOpMode <|-- BlueTeleOp
    IvyManualOpMode <|-- RedTeleOp
    IvyAutoOpMode <|-- BlueAuto
    IvyAutoOpMode <|-- RedAuto
    Procedure <|-- ShotTableTuner
    TuningOpMode <|-- TestShotOpMode
    ShotTableTuner ..> TestShotOpMode : runs one per test shot
```

- **IvyManualOpMode and IvyAutoOpMode** hold all the OpMode logic. Each asks `allianceColor()` and sets `ALLIANCE_COLOR` **before** `Robot.init`. `allianceColor()` is **abstract** (shown in italics): the shared class doesn't fill it in, and each color version must.
- **BlueTeleOp, RedTeleOp, BlueAuto and RedAuto** only fill in `allianceColor()`. These are what the drive team picks on the Driver Station. Blue Auto preselects Blue TeleOp, and Red Auto preselects Red TeleOp.
- **ServoTuningOpMode**, **FlywheelTuningOpMode** and **TurretCalibrationOpMode** are test tools, in `opmodes/`. They appear in the Driver Station's TeleOp list in the "Tuning" group. They create only the parts they need, not the whole `Robot`. The ones that use subsystems set `Robot.getInstance().telemetry` themselves, because the subsystems' `periodic()` commands write telemetry through `Robot`.
- **ShotTableTuner** and **TestShotOpMode** are in `pedroPathing/Procedures/ShotTableTuner.java`, registered in `pedroPathing/Tuning.java`. They run in Pedro's AutoTune web page. They were generated with AI from the prompt in [Appendix C](#appendix-c).

<a name="state-diagrams"></a>
## 5. State Diagrams

### 5.1 Turret modes

```mermaid
stateDiagram-v2
    [*] --> HOLD : OpMode starts (holds where it is)

    HOLD --> TRACK : trackCommand starts
    TRACK --> HOLD : trackCommand ends (cancelled)
    HOLD --> HOLD : turnToCommand, homeCommand, dpad preset (new target angle)
    TRACK --> TRACK : dpad preset while not locked (new target angle)

    state TRACK {
        [*] --> NotLocked : stays where it is
        NotLocked --> Locked : new frame shows target
        Locked --> Locked : new frame → aim at target
        Locked --> NotLocked : no target for LOST_TIMEOUT_S (stays at last aim)
    }
```

`Locked` and `NotLocked` aren't a separate field. They're what `isLocked()` answers. In every mode, the periodic drives the motor toward `targetDeg` and enforces the -150° to 150° limits.

### 5.2 The robot as a whole while shooting

This isn't the state of any one class. It's a picture of what you'd **see the robot doing**, combining the turret, flywheel, hood and gate.

```mermaid
stateDiagram-v2
    [*] --> Idle

    Idle --> Shooting : RT pressed → cancel home, schedule shoot

    state Shooting {
        [*] --> Looking : gate closed, flywheel to MIN_LAUNCH_RPM, turret TRACK
        Looking --> Aiming : turret locked → aimShotCommand sets RPM + hood
        Aiming --> Looking : target lost
        Aiming --> Firing : first time ready → gate opens
        Firing --> Firing : gate stays open, aimShotCommand keeps adjusting
    }

    Shooting --> Homing : RT released → cancel shoot, schedule home
    Homing --> Shooting : RT pressed again
    Homing --> Idle : turret and hood home
```

---

<a name="sequence-diagrams"></a>
## 6. Sequence Diagrams

### 6.1 Trigger pressed → lock → shooting

```mermaid
sequenceDiagram
    autonumber
    actor Op as Driver
    participant Bnd as Bindings / Button
    participant Sch as Ivy Scheduler
    participant Gate
    participant Sh as Shooter
    participant Tur as Turret
    participant LL as Limelight
    participant Aim as aimShotCommand
    participant FB as createFeedBallsCommand
    participant Hood

    Op->>Bnd: RT > 0.5 (pressed)
    Bnd->>Sch: cancel(home), schedule(shoot)
    par step 1
        Sch->>Gate: closeCommand → close()
    and
        Sch->>Sh: spinUpCommand → target MIN_LAUNCH_RPM
    end
    Sch->>Tur: trackCommand starts → mode TRACK

    loop every loop while the trigger is held
        Note over Tur,LL: turret periodic (TRACK)
        Tur->>LL: valid target? frame time? tx?
        alt new frame with target
            Tur->>Tur: target = angle + tx
        else same frame, or no target
            Tur->>Tur: keep current target
        end
        Note over Sh: shooter periodic powers the motor toward its target RPM

        Sch->>Aim: execute
        opt turret.isLocked()
            Aim->>LL: getFilteredTy()
            Aim->>Sh: setRPM(table rpm)
            Aim->>Hood: setPosition(table hood)
        end
    end

    Sch->>FB: wait until ready to fire
    Note over FB: turret.isAimed() and<br/>shooter.isFlywheelReady() and<br/>hood.isAtTarget()
    FB->>Gate: openCommand (gate stays open, balls feed)
```

### 6.2 Using a dpad preset to find the target

```mermaid
sequenceDiagram
    autonumber
    actor Op as Driver
    participant Tur as Turret
    participant LL as Limelight

    Note over Tur: TRACK, not locked (target out of view)
    Op->>Tur: dpad → presetCommand(angle) → usePreset(angle)
    Tur->>Tur: target = preset angle (still TRACK)
    loop turning toward the preset
        Tur->>LL: new frame with target?
    end
    LL-->>Tur: yes, tx
    Tur->>Tur: target = angle + tx → locked
```

### 6.3 Trigger released → home

```mermaid
sequenceDiagram
    autonumber
    actor Op as Driver
    participant Bnd as Bindings / Button
    participant Sch as Ivy Scheduler
    participant Shoot as shoot (group)
    participant Gate
    participant Sh as Shooter
    participant Hood
    participant Tur as Turret

    Op->>Bnd: RT < 0.5 (released)
    Bnd->>Sch: cancel(shoot)
    Sch->>Shoot: stop all commands inside
    Shoot->>Tur: trackCommand end → mode HOLD
    Bnd->>Sch: schedule(home)
    Sch->>Gate: closeCommand → close()
    par
        Sch->>Sh: idleCommand → target FLYWHEEL_IDLE_RPM (coast)
    and
        Sch->>Hood: homeCommand (until at home)
    and
        Sch->>Tur: homeCommand → HOLD at 0° (until there)
    end
```

---

<a name="build-guide"></a>
## 7. Build guide (pseudo code)

This section is a set of **tasks**, one per class. Each task tells you:

- **Fields**: things the class *remembers* between loops. These are declared at the top of the class.
- **Local variables**: temporary values that only exist while one method runs. Declare them inside that method.
- **Steps**: what each method needs to do, in order.
- **Check your work**: a quick way to test before moving on.

Writing the Java is up to you, but **Appendix A** shows example code for each new pattern. Do the tasks **in order**, because later tasks use the earlier classes. Use the diagrams above to see how everything connects.

<a name="ivy"></a>
### 7.0 Ivy in one minute

- A **command** is a job the robot does. Every command has four parts:
  - **start**: runs once when the command begins.
  - **execute**: runs every loop while the command is active.
  - **done**: a yes/no question asked every loop. "Yes" means the command finishes. If you leave it out, the answer is always "no", so the command runs until it's cancelled.
  - **end**: runs once when the command stops, whether it finished, was cancelled or was interrupted.
- You make a command with `Command.build()`, then fill in only the parts you need.
- **requiring(...)** lists the robot parts a command uses. If a new command needs the same parts as a running one, Ivy stops the old one and starts the new one.
- Ready-made small commands (add `import static com.pedropathing.ivy.commands.Commands.*;`):
  - `instant(...)` does one thing and finishes right away.
  - `infinite(...)` does something every loop, forever.
  - `waitUntil(...)` finishes as soon as a condition becomes true.
  - `waitMs(...)` finishes after a number of milliseconds.
- Groups that combine commands (add `import static com.pedropathing.ivy.groups.Groups.*;`):
  - `sequential(a, b, c)` runs a, then b, then c.
  - `parallel(a, b, c)` runs all three at once, and finishes when all are done.
  - `race(a, b)` runs both at once, and stops both as soon as either one finishes.
- Any scheduled command can be stopped with `.cancel()`.
- The **Scheduler** runs every scheduled command once per loop when you call `Scheduler.execute()`.

**Instant commands that need a requirement:** add `.requiring(this)` right after `instant(...)`, like `instant(this::open).requiring(this)`. The intake commands already work this way. Building the same thing with `Command.build()` also works (see Appendix A.2): put the action in **start**, make **done** always return true, and add `.requiring(this)`.

---

<a name="hardware-classes"></a>
### 7.0b Hardware classes (no SolversLib)

The team no longer uses SolversLib. Use the FTC SDK's own classes for hardware, and Pedro Pathing's controller for PID:

| For | Use | How |
|---|---|---|
| A motor | `DcMotorEx` (FTC SDK) | `hardwareMap.get(DcMotorEx.class, "name")` |
| Motor power | `setPower(power)` | -1 to 1 |
| Motor encoder position | `getCurrentPosition()` | encoder ticks |
| Motor speed | `getVelocity()` | encoder ticks per second |
| Doing our own control | `setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER)` | The hub's own control is off, but the encoder still counts |
| Resetting an encoder to 0 | `setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER)`, then set the mode back to `RUN_WITHOUT_ENCODER` | |
| Brake or coast at zero power | `setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE)` or `FLOAT` | |
| Reversing a motor | `setDirection(DcMotorSimple.Direction.REVERSE)` | If positive power turns it the wrong way |
| A servo | `Servo` (FTC SDK) | `hardwareMap.get(Servo.class, "name")` |
| Servo position | `setPosition(pos)` | 0 to 1 |
| Keeping a number in a range | `Range.clip(value, min, max)` (FTC SDK) | |
| PID control | `PIDController` from Pedro Pathing (`com.pedropathing.controllers`) | `new PIDController(kP, kI, kD)`, then `calculate(target, error)` every loop, where `error = target − current`. `reset()` clears it. |

**Watch out:** Pedro's `calculate` takes the **error** as its second number, not the current position. SolversLib's took the current position, so old code and examples online may look different.

---

<a name="task-1"></a>
### Task 1: Constants (`globals/Constants.java`)

Add these named numbers. Most need to be measured or tuned on the real robot. Put the starting value in, and add a comment saying "TUNE" until it has been checked.

**Tuning tools (in `opmodes/`, "Tuning" group on the Driver Station).** The [tuning guide](tuning_guide.md) walks through using each one:
- **Servo Tuning** (`ServoTuningOpMode`): finds every servo number below. Dpad left/right chooses the gate, hood or kicker. Press A to enable the chosen servo (nothing is sent to a servo until you do), then nudge it with dpad up/down (0.01) or the bumpers (0.05).
- **Flywheel Tuning** (`FlywheelTuningOpMode`): finds `FLYWHEEL_KS` and `FLYWHEEL_KV`. It runs the wheel at a power you choose and shows the RPM and a KV estimate.

#### Flywheel

| Constant | What it means | Starting value / how to find it |
|---|---|---|
| `FLYWHEEL_TICKS_PER_REV` | Encoder ticks in one turn of the **flywheel** | Look up the motor's encoder ticks per rev (28 for a bare goBILDA or REV motor at the motor shaft). If there's a gear or belt between motor and flywheel, multiply by how many times the motor turns for one flywheel turn. |
| `MIN_LAUNCH_RPM` | Speed to spin up to before we know where the target is | Use the **lowest RPM in your shot table** (Task 8), so the wheel never has to slow down once it locks on. Start at about 2000 until the table exists. |
| `FLYWHEEL_IDLE_RPM` | Speed between shots. **0 means coast** (no power). | Start at **0** to save battery. If the first shot takes too long to spin up, try about half of `MIN_LAUNCH_RPM` and check how fast the battery drains during a practice match. |
| `FLYWHEEL_RPM_TOLERANCE` | How close to the target counts as "at speed" | Start at 50. Make it smaller if shots land inconsistently. |
| `FLYWHEEL_KS` | Power needed just to overcome friction | In **Flywheel Tuning**, raise the power slowly from 0. The power where the wheel *just* starts turning is `KS`. |
| `FLYWHEEL_KV` | Power needed per RPM | In **Flywheel Tuning**, run at about 0.8 power, let the RPM settle, and read the "KV estimate". It works out (power − `KS`) ÷ RPM, adjusted for battery voltage. Check it again at about 0.5. The two should be close; use their average. |
| `FLYWHEEL_KP` | How hard to correct when the speed is off | Start at 0. Once `KV` is good and the Shooter class works (Task 5), raise it in small steps until the speed recovers quickly after a shot without wobbling. |
| `FLYWHEEL_NOMINAL_VOLTAGE` | Battery voltage the gains were tuned at | 12.0 |

#### Turret

| Constant | What it means | Starting value / how to find it |
|---|---|---|
| `TURRET_TICKS_PER_DEG` | Encoder ticks for one degree of turret rotation. A `double`, not an `int`. | (motor ticks per rev × how many motor turns per turret turn) ÷ 360. Check it with the calibration OpMode (Task 7). |
| `TURRET_MIN_DEG` | Lowest safe angle | -150 |
| `TURRET_MAX_DEG` | Highest safe angle | 150. **0° is home, with the turret facing the back of the robot.** The hard stops are just past -150° and 150°, so the turret covers 300°, not a full circle. It **can't reach the 60° straight ahead of the robot** (from 150° round to -150°). If the target is there, the turret waits at the nearest limit, shows OUT OF RANGE, and won't shoot until the driver turns the robot. |
| `TURRET_HOME` | Home angle | 0. Mark the home position on the robot. |
| `TURRET_MAX_POWER` | Most power the turret may use | Already exists (0.6). Start at 0.3 while testing. |
| `TURRET_KP`, `TURRET_KI`, `TURRET_KD` | Turret PID gains (`KI` is the integral gain) | Start `KP` at 0.01 and raise it until the turret reaches a target quickly. Add a little `KD` if it overshoots. Leave `KI` at 0 unless the turret stops just short of its target. |
| `TURRET_AIM_TOLERANCE_DEG` | How close counts as "aimed" | Start at 1.5. Make it bigger if the turret never says it's aimed, and smaller if shots miss to the side. |
| `LOST_TIMEOUT_S` | How long after the last frame with the target the turret still counts as locked | 0.25. Raise it if the lock flickers. |
| `TURRET_PRESET_BACK_DEG` | Dpad down: face the back (home) | 0. There's no front preset: straight ahead is out of reach. |
| `TURRET_PRESET_LEFT_DEG`, `TURRET_PRESET_RIGHT_DEG` | Dpad left / right: face each side | 90 and -90. Check which way is positive with the calibration OpMode (Task 7), and swap them if needed. |
| `TURRET_MANUAL_DEG_PER_S` | How fast the stick turns the turret in the calibration OpMode | 60 |

The presets are **relative to the robot**, so they're the same for red and blue.

#### Hood and gate

| Constant | What it means | Starting value / how to find it |
|---|---|---|
| `HOOD_HOME` | Hood servo position when stored | Use Servo Tuning to find the stored position. |
| `HOOD_MIN`, `HOOD_MAX` | Lowest and highest safe hood positions | Use Servo Tuning to find where it stops before hitting anything. Never send a value outside these. |
| `GATE_OPEN`, `GATE_CLOSED` | Gate servo positions | Use Servo Tuning. |
| `GATE_SINGLE_SHOT_MS` | How long the shot tuner opens the gate to let exactly one ball through | 300. Raise it if the ball doesn't get through, and lower it if a second ball follows. |

#### Limelight

| Constant | What it means | Starting value / how to find it |
|---|---|---|
| `TY_ALPHA` | How much to smooth the `ty` reading (0 to 1; smaller is smoother but slower to react) | 0.3. Lower it if the flywheel speed jitters while locked. |
| `TAG_SWITCH_AREA_RATIO` | How much bigger another tag must look before switching to it | 1.5 (50% bigger). Raise it if the turret flicks between two tags. |

All values should be `double`. Servo positions are fractions between 0 and 1.

---

<a name="task-2"></a>
### Task 2: Gate (`subsystems/Gate.java`)

The gate opens to let balls up into the flywheel and closes to hold them back.

**Fields:**
- `gate`: the gate servo
- `open`: true/false, whether the gate is open. Starts as false.

**Constructor:** get the servo from the hardware map as a `Servo`, then call `close()`. That sends `GATE_CLOSED` to the servo, so the gate always starts closed.

**Method `open()`** sends `GATE_OPEN` to the servo with `setPosition`, and sets `open` to true.

**Method `close()`** sends `GATE_CLOSED` to the servo, and sets `open` to false.

**Method `isOpen()`** returns `open`.

**Method `openCommand()`** returns `instant(this::open).requiring(this)`: a command that opens the gate and finishes right away.

**Method `closeCommand()`** returns `instant(this::close).requiring(this)`.

Both commands require the gate, so two commands can never move the gate at the same time.

**Method `periodic()`** returns a command with **no** requirements. Every loop it adds whether the gate is open to telemetry.

**Check your work:** bind one test button to `openCommand()` and another to `closeCommand()`, and watch the gate move.

---

<a name="task-3"></a>
### Task 3: Hood (`subsystems/Hood.java`, new)

Move the hood servo out of `Turret` into its own class. The hood just sits at whatever position it was last given.

**The servo hasn't been chosen yet, so `isAtTarget()` is a stub for now.** Write the method with a `// TODO` comment, and the rest of the robot can use it as normal. When the servo is chosen, fill it in using one of these:
- **Servo with a feedback wire** (some Axon servos have a 4th wire): read the wire on an analog port and compare the real position to `targetPos`.
- **Plain servo:** a plain servo can't report where it is, so estimate it. Remember when the hood last moved and how far, and return true once enough time has passed for a move that size.

**Fields:**
- the hood servo
- `targetPos`: the last position sent, starts at `HOOD_HOME`

**Constructor** steps:
1. Get the servo from the hardware map as a `Servo`.
2. Send `HOOD_HOME` **straight to the servo** with `setPosition`. Don't use `setPosition` here: `targetPos` already equals `HOOD_HOME`, so `setPosition` would see "no change" and skip sending it.

**Method `setPosition(double pos)`** returns nothing. Steps:
1. Keep `pos` between `HOOD_MIN` and `HOOD_MAX`.
2. If `pos` is very close to `targetPos` (less than 0.005 apart), return. It's the same spot.
3. Save `pos` into `targetPos` and send it to the servo.

**Method `hoodToHome()`** calls `setPosition(HOOD_HOME)`.

**Method `isAtTarget()`** returns true/false. **Stub:** return true, with a `// TODO` comment saying it needs a real check once the servo is chosen. Until then, the robot may fire before the hood has finished moving.

**Method `homeCommand()`** returns a `Command` built with `Command.build()`:
- **start:** call `hoodToHome()`.
- **done:** return `isAtTarget()`.
- **requiring:** `this`.

**Method `periodic()`** returns a command with **no** requirements. Every loop it adds the hood's target position to telemetry. (The servo's `getPosition()` returns the last position **sent**, not where the hood really is, so don't label it "actual".)

**Check your work:** bind test buttons to `setPosition(HOOD_MIN)`, `setPosition(HOOD_MAX)` and `homeCommand()`, and watch the hood move.

---

<a name="task-4"></a>
### Task 4: Limelight (`subsystems/Limelight.java`)

The Limelight class is the **only** place that reads the camera. Once per loop, its periodic reads the latest result, **picks which tag to use**, and saves that tag's numbers in fields. Everything else (the turret, `aimShotCommand`) just asks for those saved numbers. That way every part of the robot uses the same tag from the same frame.

We use the camera's numbers directly. `tx` aims the turret. `ty` is the key into the shot lookup table, so there's no need to measure heights or work out the real distance.

The camera setup itself (pipelines, tag ID filters, crosshair) is in `limelight_setup.md`. Do that first.

**Fields:**
- the Limelight (already there)
- `expectedPipeline`: the pipeline we last switched to
- `hasTarget`: true/false. Whether the chosen tag was in the last frame.
- `tagId`: the ID of the chosen tag. Starts as -1, meaning "none".
- `tx`, `ty`, `area`: the chosen tag's numbers from the last frame. `area` is how big the tag looks in the image.
- `frameTime`: the timestamp of the last frame read. Starts as `Double.NaN`.
- `filteredTy`: the smoothed `ty`
- `hasTy`: true/false, starts as false. Whether `filteredTy` holds a real value yet.
- `sinceSeen`: a timer that restarts every time the tag is seen

**Constructor:** after starting the camera, call `pipelineSwitcher` with our alliance's pipeline (`RED_PIPELINE` if `ALLIANCE_COLOR` is red, otherwise `BLUE_PIPELINE`). That way the camera and `expectedPipeline` agree from the very first loop. If they didn't, every frame would be thrown out as "old pipeline".

**Method `pipelineSwitcher(int pipeline)`** (already exists). Add two things:
1. Save `pipeline` into `expectedPipeline`.
2. Set `hasTarget` to false and `tagId` to -1. Anything seen so far was from the old pipeline.

**Simple getters:** `hasValidTarget()` returns `hasTarget`. `getTagId()`, `getTx()`, `getTy()`, `getFrameTime()` and `getFilteredTy()` return their fields.

**Method `periodic()`** returns a command with **no** requirements. Its **execute** step does this every loop (Appendix A.6 and A.8 show example code):

1. *Local variable:* `result`, the latest result from the Limelight.
2. **Ignore bad or old results.** If `result` is null, or not valid, or its pipeline index isn't `expectedPipeline`, set `hasTarget` to false and skip to step 7. Right after a pipeline switch, the camera can still send a frame or two from the old pipeline.
3. **Skip repeats.** *Local variable:* `newTime`, the result's timestamp. If `newTime` equals `frameTime`, this is the same frame as last loop: change nothing and skip to step 7. Otherwise save `newTime` into `frameTime`. (Look up the exact method name for the result's timestamp in the FTC SDK's `LLResult` documentation.)
4. **Pick a tag.** *Local variable:* `tags`, the result's list of AprilTags (`getFiducialResults()`).
   1. If `tags` is empty, set `hasTarget` to false and skip to step 7.
   2. *Local variable:* `biggest`, the tag in the list with the largest area. That's the closest one.
   3. *Local variable:* `current`, the tag in the list whose ID equals `tagId`, if there is one.
   4. **Choose:** if there's a `current` tag, keep it, **unless** `biggest` is more than `TAG_SWITCH_AREA_RATIO` times bigger than it. In that case switch to `biggest`. If there's no `current` tag, use `biggest`.
5. **Save the chosen tag's numbers.**
   1. Decide whether the smoothing must start fresh. Set `hasTy` to false if the chosen tag's ID is different from `tagId` (a different tag), or if `sinceSeen` shows more than `LOST_TIMEOUT_S` seconds (an old value shouldn't be blended with a new sighting).
   2. Save `tx` from its X degrees, `ty` from its Y degrees, its `area`, and its ID into `tagId`.
   3. Set `hasTarget` to true and restart `sinceSeen`.
6. **Smooth `ty`.** If `hasTy` is false, set `filteredTy` to `ty` and `hasTy` to true. Otherwise: `filteredTy` = `filteredTy` + `TY_ALPHA` × (`ty` − `filteredTy`). This moves the smoothed value part of the way toward the new reading.
7. Add `hasTarget`, `tagId`, `tx`, `ty` and `filteredTy` to telemetry.

Make sure only **one** `Limelight` is ever created (in `Robot`), and that `start()` is only called in its constructor.

**Check your work:** schedule `periodic()` and watch telemetry.
- Move the robot left and right: `tx` should change. Drive closer and farther: `ty` and `filteredTy` should change, with `filteredTy` a little smoother.
- Write down whether `tx` goes **positive** when the target is to the **right**. You'll need that in Task 6.
- If you can get two of your alliance's tags in view, check that `tagId` shows the closer one, and that it doesn't flick between them.
- Switch pipelines (red and blue) and check that only that alliance's tags are reported.

---

<a name="task-5"></a>
### Task 5: Shooter / flywheel (`subsystems/Shooter.java`)

The flywheel only needs to remember **one number**: the speed it should be going, `targetRPM`. Commands change it, and `periodic()` powers the motor to reach it. There's no need for a mode enum: the target speed *is* its state. (See Appendix A.4.)

**Fields:**
- the flywheel motor (already there)
- the battery voltage sensor
- `targetRPM`: starts at `FLYWHEEL_IDLE_RPM`

**Constructor** steps:
1. Get the flywheel motor from the hardware map as a `DcMotorEx`.
2. Set its mode to `RUN_WITHOUT_ENCODER`. That turns off the hub's own speed control, because we do the speed control ourselves. The encoder still counts, so `getVelocity()` still works.
3. Set the motor's zero-power behavior to **float** (`DcMotor.ZeroPowerBehavior.FLOAT`). When power is 0, the wheel coasts instead of braking. That saves battery and keeps some speed for the next shot.
4. Get the battery voltage sensor from the hardware map.

**Method `setRPM(double rpm)`** saves `rpm` into `targetRPM`. **The field goes on the left of the `=`.**

**Method `idle()`** sets `targetRPM` to `FLYWHEEL_IDLE_RPM`.

**Method `stop()`** sets `targetRPM` to 0, so the wheel coasts to a stop whatever the idle speed is. The tuning tools use it between tests.

**Method `getCurrentRPMs()`** returns the current speed in RPM. Steps:
1. *Local variable:* `ticksPerSecond`, from the motor's `getVelocity()`. It's in encoder ticks per second.
2. Return `ticksPerSecond` × 60 ÷ `FLYWHEEL_TICKS_PER_REV`.

**Method `isFlywheelReady()`** returns true only if **both**:
- `targetRPM` is greater than 0
- the difference between `getCurrentRPMs()` and `targetRPM` (always positive) is no more than `FLYWHEEL_RPM_TOLERANCE`

**Method `spinUpCommand()`** returns an instant command that calls `setRPM(MIN_LAUNCH_RPM)` and requires `this`.

**Method `idleCommand()`** returns an instant command that calls `idle()` and requires `this`.

**Method `periodic()`** returns a command with **no** requirements, so nothing ever interrupts it. Its **execute** step does this every loop:
1. *Local variable:* `power`, starts at 0.
2. If `targetRPM` is more than 0:
   1. *Local variable:* `feedforward` = `FLYWHEEL_KS` + `FLYWHEEL_KV` × `targetRPM`. This is the power that *should* hold the target speed.
   2. *Local variable:* `feedback` = `FLYWHEEL_KP` × (`targetRPM` − `getCurrentRPMs()`). This adds power when the wheel is too slow, which also makes it spin up faster.
   3. `power` = (`feedforward` + `feedback`) × `FLYWHEEL_NOMINAL_VOLTAGE` ÷ battery voltage. This gives the same speed on a fresh or tired battery.
3. Keep `power` between 0 and 1. **Never negative**, so the motor never brakes the wheel. If it's going faster than the target, it just coasts down.
4. Set the motor power to `power`.
5. Add `getCurrentRPMs()` and `targetRPM` to telemetry.

If `FLYWHEEL_IDLE_RPM` is 0, idling gives power 0, and the float setting makes the wheel coast.

**Check your work:** schedule `periodic()`, and bind test buttons to `setRPM(3000)` and `idle()`. The RPM should climb to about 3000 and hold. On idle, it should coast down slowly, not stop sharply.

---

<a name="task-6"></a>
### Task 6: Turret (`subsystems/Turret.java`)

The turret has two modes, `HOLD` and `TRACK`, and a target angle. Commands change them, and `periodic()` drives the motor. The turret is **given** the Limelight in its constructor; it doesn't create its own. Read section 2.5 first, and see Appendix A.1 for example code.

**Enum `TurretMode`:** `HOLD`, `TRACK`.

**Static field:**
- `encoderZeroed`: true/false, starts as false. It's static, so it keeps its value between OpModes until the robot app restarts (see section 3.5 and Appendix A.5).

**Fields:**
- the turret motor, a `DcMotorEx` (replaces the SolversLib `MotorEx`)
- `inRange`: true/false, starts as true. False when the target is in the gap the turret can't reach.
- `pid`: a Pedro Pathing `PIDController`, made with `TURRET_KP`, `TURRET_KI` and `TURRET_KD` (replaces the SolversLib one)
- `limelight`: passed into the constructor
- `mode`: starts as `HOLD`
- `targetDeg`: set in the constructor
- `lastFrameTime`: the timestamp of the last camera frame used. Starts as `Double.NaN`.
- `seenTarget`: true/false. Whether the target has been seen since tracking started.
- `sinceSeen`: a timer that restarts every time the target is seen

Remove the hood servo from this class, and stop creating a `Limelight` here.

**Constructor** (takes the hardware map **and** the `Limelight`). Steps:
1. Save the Limelight into the field.
2. Get the motor from the hardware map as a `DcMotorEx`, set it to brake at zero power (`DcMotor.ZeroPowerBehavior.BRAKE`), and set its mode to `RUN_WITHOUT_ENCODER`. The encoder still counts in that mode.
3. Decide whether to zero the encoder:
   - In **auto** (`OP_MODE_TYPE` is `AUTO`): always reset the encoder to 0. The turret is placed at home for the match. To reset it, set the mode to `STOP_AND_RESET_ENCODER`, then back to `RUN_WITHOUT_ENCODER`.
   - In **TeleOp**: only reset it if `encoderZeroed` is false. That means no OpMode has zeroed it since the robot app started, so the turret must be at home now.
   - After resetting, set `encoderZeroed` to true.
4. Set `targetDeg` to the current angle, so the turret holds where it is instead of swinging to home when the OpMode starts.

**Check before relying on this:** `STOP_AND_RESET_ENCODER` must only ever be used in this one place. Nothing else in the code may reset the turret's encoder. Test it: run auto, leave the turret turned to about 90°, then start TeleOp. Telemetry should still show about 90°.

**Method `getAngleDeg()`** returns the motor's `getCurrentPosition()` ÷ `TURRET_TICKS_PER_DEG`.

**Method `wrap(double deg)`** returns a double. It turns any angle into the same direction between -180 and 180. Steps:
1. While `deg` is -180 or less, add 360.
2. While `deg` is more than 180, subtract 360.
3. Return `deg`.

*Example:* 250 becomes -110 (same direction). -200 becomes 160.

**Method `limit(double deg)`** returns `deg` kept between `TURRET_MIN_DEG` and `TURRET_MAX_DEG` (-150 to 150). The turret covers only 300°, so `wrap` alone isn't enough: a direction like 170° is real but out of reach. `limit` turns it into 150°, the closest the turret can get.

**Methods that change what the turret is doing:**
- **`setTargetAngle(double deg)`**: set `mode` to `HOLD`, `targetDeg` to `limit(wrap(deg))`, and `inRange` to true.
- **`hold()`**: set `mode` to `HOLD`, `targetDeg` to the current angle, and `inRange` to true. The turret stays where it is.
- **`startTracking()`**: set `mode` to `TRACK`, `seenTarget` to false, and `inRange` to true. **Don't change `targetDeg`**: the turret stays where it is and looks there first.
- **`usePreset(double deg)`**: called by the dpad.
  - If `mode` is `TRACK` and the turret is **locked**, do nothing. It's already on the target.
  - If `mode` is `TRACK` and **not** locked, set `targetDeg` to `limit(wrap(deg))` and stay in `TRACK`, so it looks there.
  - If `mode` is `HOLD`, call `setTargetAngle(deg)`, so it turns there now, ready for the next shot.

**Question methods:**
- **`getMode()`** returns `mode`.
- **`getTargetDeg()`** returns `targetDeg`.
- **`atTarget()`** returns true if the difference between `getAngleDeg()` and `targetDeg` (always positive) is less than `TURRET_AIM_TOLERANCE_DEG`.
- **`isLocked()`** returns true if **all three**: `mode` is `TRACK`, `seenTarget` is true, and `sinceSeen` shows less than `LOST_TIMEOUT_S`.
- **`isInRange()`** returns `inRange`: false when the target is in the gap straight ahead that the turret can't reach.
- **`isAimed()`** returns true if `isLocked()` **and** `isInRange()` **and** `atTarget()`. This is the turret's "ready to shoot" answer. Without `isInRange()`, the turret would reach the limit, count as "at target", and shoot the wrong way.

**Commands** (Appendix A.2 and A.3 show examples of each kind):
- **`trackCommand()`** is a **while-running** command built with `Command.build()`:
  - **start:** call `startTracking()`.
  - **done:** leave it out, so it runs until cancelled.
  - **end:** call `hold()`. **This is required.** Without it, the turret keeps tracking after the trigger is released.
  - **requiring:** `this`.
- **`turnToCommand(double deg)`** is a **set-state** command that waits until the turret arrives:
  - **start:** call `setTargetAngle(deg)`.
  - **done:** return `atTarget()`.
  - No **end** step: the turret keeps holding that angle.
  - **requiring:** `this`.
- **`homeCommand()`** returns `turnToCommand(TURRET_HOME)`.
- **`presetCommand(double deg)`** returns an instant command that calls `usePreset(deg)`. It has **no** requirement (see section 2.2).

**Method `periodic()`** returns a command with **no** requirements. Its **execute** step does this every loop:

1. **If `mode` is `TRACK`, check for a new camera frame:**
   1. *Local variables:* `seesTarget` = the Limelight's `hasValidTarget()`, and `frameTime` = the Limelight's `getFrameTime()`.
   2. If `seesTarget` **and** `frameTime` is different from `lastFrameTime` (a new frame showing the target):
      - Save `frameTime` into `lastFrameTime`.
      - *Local variable:* `wanted` = `wrap(current angle + tx)`. The camera turns with the turret, so `tx` says how much further to go. *(If Task 4 showed `tx` is negative when the target is right, use **minus** here.)*
      - Set `inRange` to true if `wanted` is between `TURRET_MIN_DEG` and `TURRET_MAX_DEG`, otherwise false.
      - Set `targetDeg` to `limit(wanted)`. Out of reach, the turret waits at the nearest limit.
      - Set `seenTarget` to true and restart `sinceSeen`.
   3. Otherwise, do nothing. Keep `targetDeg` as it is: the same frame was already used, or the target isn't in view, so stay at the last aim.
2. **Drive the motor toward `targetDeg`** (the same in both modes):
   1. *Local variable:* `angle` = `getAngleDeg()`.
   2. *Local variable:* `power` = `pid.calculate(targetDeg, targetDeg − angle)`. **Pedro's `PIDController` takes the target and the error** (how far away you are), not the current position.
   3. Keep `power` between −`TURRET_MAX_POWER` and +`TURRET_MAX_POWER`.
   4. **Safety:** if `angle` is at or below `TURRET_MIN_DEG` and `power` is negative, set `power` to 0. If `angle` is at or above `TURRET_MAX_DEG` and `power` is positive, set `power` to 0.
   5. Set the motor power.
3. Add `mode`, `angle`, `targetDeg` and `isLocked()` to telemetry, and "OUT OF RANGE" when `inRange` is false.

**Check your work, in this order:**
1. Do the calibration OpMode (Task 7) first. It tests the angle and the limits.
2. Bind a button so that pressing it schedules `trackCommand()` and releasing it cancels the same command. With the target in view, the turret should lock on and follow it as you move the robot. With the target out of view, it should stay still. When you let go, telemetry should show `HOLD`.
3. While tracking, cover the camera for a moment. The turret should stay at its last aim and pick the target back up when you uncover it.
4. Bind a button to `homeCommand()`. The turret should return to 0 (facing the back).
5. Track a target, then turn the robot so the target is straight ahead. The turret should stop at the limit and show OUT OF RANGE, and `isAimed()` should stay false.

---

<a name="task-7"></a>
### Task 7: Turret calibration OpMode (`Opmode/TurretCalibrationOpMode.java`, new)

A TeleOp just for the turret. Use it to check `TURRET_TICKS_PER_DEG`, test the angle limits, and find which way is positive, so the left and right presets are the right way round.

**This OpMode has already been written** (generated with AI). It shows the raw encoder ticks straight from the motor, so those are real from the start. The angles, the button moves and `tx` only work once the Turret (Task 6) and Limelight (Task 4) are finished. The steps below describe what it does.

It reads the gamepad directly. It doesn't use `Robot`, `Bindings` or the shoot commands, so it stays simple.

**Before you start:** put the turret at home. The turret zeroes its encoder when this OpMode starts if nothing has zeroed it yet.

**`runOpMode` steps:**
1. Set `OP_MODE_TYPE` to `TELEOP`, call `Scheduler.reset()`, and set `Robot.getInstance().telemetry` to this OpMode's telemetry. The subsystems' `periodic()` commands write telemetry through `Robot`, and `Robot.init` isn't called here.
2. Create a `Limelight`, then a `Turret`, passing it the Limelight.
3. Schedule the turret's and the Limelight's `periodic()` commands.
4. *Local variables:* a loop timer, and `lastTime`.
5. Wait for start.
6. Every loop:
   1. Work out `dt`, the seconds since the last loop.
   2. **Stick:** if gamepad1's left stick x is pushed past 0.05, call the turret's `setTargetAngle` with (`getTargetDeg()` + stick × `TURRET_MANUAL_DEG_PER_S` × `dt`). Because this goes through `setTargetAngle` and periodic, the angle limits still apply.
   3. **Buttons** for checking the angle: A → `setTargetAngle(0)`, B → `setTargetAngle(90)`, X → `setTargetAngle(-90)`, Y → `setTargetAngle(TURRET_MAX_DEG)`.
   4. Call `Scheduler.execute()`.
   5. Show on telemetry: the turret angle in degrees, the raw encoder ticks, the target angle, whether the Limelight sees the target, and `tx`.
   6. Call `telemetry.update()`.

**How to use it:**
1. **Check ticks per degree:** press B. Measure the real angle with a protractor or a phone app. If it isn't 90°, fix `TURRET_TICKS_PER_DEG` and try again. Note which way is positive.
2. **Check the limits:** use the stick to drive slowly toward -150° and 150°. The turret must stop at each one **before** it touches the hard stop.
3. **Set the side presets:** when you pressed B (90°), did the turret turn to the robot's **left** or **right**? If left, `TURRET_PRESET_LEFT_DEG` is 90 and `TURRET_PRESET_RIGHT_DEG` is -90. If right, swap them.
4. **Check `tx`:** point the turret at the target with the stick. `tx` should get close to 0 when the shooter is lined up with the target. If it isn't, the crosshair needs adjusting (see `limelight_setup.md`).

---

<a name="task-8"></a>
### Task 8: ShotTable (`shooting/ShotTable.java`, new)

Turns the Limelight's smoothed `ty` into a flywheel speed **and** a hood position. Every row of the table has both.

**Why it's a class but not a subsystem:** it holds data (the rows) and behavior (looking up and blending between rows), so it's a class. But it has no hardware, no periodic and no requirements, so it doesn't go in `subsystems/`. Put it in a new `shooting/` folder. It's also the one part of the shooter you can test without a robot.

**The table lives in a file: `TeamCode/src/main/assets/shot_table.json`.** It's part of the code base, so it's in GitHub, and every change is committed and reviewed like code. To change the table, edit the file (or paste in new output from the shot tuner), commit, and deploy.

**The file's format:**

```json
{
  "key": "ty",
  "rows": [
    { "ty": 14.0, "rpm": 2400, "hood": 0.10 },
    { "ty": 10.0, "rpm": 2800, "hood": 0.25 },
    { "ty":  6.0, "rpm": 3200, "hood": 0.40 },
    { "ty":  2.0, "rpm": 3600, "hood": 0.52 }
  ]
}
```

- `ty` is the Limelight's **smoothed** `ty` in degrees, as shown on telemetry and in the shot tuner.
- `rpm` is the flywheel speed, and `hood` is the hood servo position (0 to 1).
- The rows can be in any order. The code sorts them.
- **If the camera's mount, tilt or crosshair height ever changes, every row is wrong** and the table must be tuned again.

**One shooting position.** If `rows` is empty (`"rows": []`), or the file is missing or broken, every `ty` gives the same shot: `SINGLE_SHOT_RPM` and `SINGLE_SHOT_HOOD` from `Constants.java`. The file starts with no rows, so the robot shoots from one position until the table is tuned. The turret still aims with `tx`; only the distance lookup is skipped.

**Helper class `ShotParams`** lives inside `ShotTable`. It has two fields, `rpm` and `hood`, and a constructor that sets both. Make it a **`public static`** class, so `ShootingCommandsFactory` and the tuning tools can read `rpm` and `hood`. A `private` inner class can only be used inside `ShotTable`.

**Fields:**
- `table`: a `TreeMap` from `ty` (Double) to `ShotParams`. A `TreeMap` keeps its keys sorted, which the lookup needs.
- `singleShot`: true/false. Whether the table is just the one `SINGLE_SHOT` row.

**Constructor `ShotTable(String jsonText)`** takes the **text** of the JSON file. Taking text, not a file name, means it can be tested with any JSON written right in a test. Steps:
1. Read the text with Android's built-in JSON classes (`JSONObject` and `JSONArray`, in `org.json`). No extra library is needed.
2. For each item in `rows`, `put` its `ty` into `table` with a new `ShotParams` of its `rpm` and `hood`.
3. If the text is broken, a row is missing a number, or `rows` is empty, **don't crash**. A crash at init would stop the whole robot, including driving. Instead, clear the table and put in one row: `SINGLE_SHOT_RPM` and `SINGLE_SHOT_HOOD` at `ty` 0. Set `singleShot` to true. The table is never empty, so the lookup always has an answer.

**Method `isSingleShot()`** returns `singleShot`, so `Robot` can show which mode it's in.

**Method `size()`** returns how many rows the table has.

**Static method `fromAsset(HardwareMap hardwareMap)`** opens `shot_table.json` from the app's assets (through `hardwareMap.appContext`), reads the whole file into a String, and returns `new ShotTable(text)`. If the file can't be opened, it passes empty text, which gives the single shot.

**Method `getMinRpms()`** returns the lowest `rpm` in the table. Use it to check `MIN_LAUNCH_RPM` matches.

**Method `fetchShotParams(double ty)`** returns a `ShotParams`, blending between rows. (`table.get(ty)` alone isn't enough: it only finds a `ty` that's exactly in the table.) Steps:
1. *Local variable:* `clampedTy`, which is `ty` kept between the table's first key and last key. Off the edge of the table, use the closest row.
2. *Local variables:* `low`, the entry with the biggest key **at or below** `clampedTy` (`floorEntry`), and `high`, the entry with the smallest key **at or above** it (`ceilingEntry`).
3. If `low` and `high` have the same key, return `low`'s value.
4. *Local variable:* `fraction` = (`clampedTy` − low key) ÷ (high key − low key). It's 0 at `low`, 1 at `high`, and in between otherwise.
5. Return a new `ShotParams` where:
   - rpm = low rpm + `fraction` × (high rpm − low rpm)
   - hood = low hood + `fraction` × (high hood − low hood)

*Example:* the table has `ty` 10 → 2800 RPM and `ty` 6 → 3200 RPM. At `ty` 8 you're halfway, so the RPM is 3000. With one row, every `ty` is clamped to that row, so it always gives the single shot.

**Check your work:**
1. With the file's `rows` empty, check `isSingleShot()` is true and every `ty` gives `SINGLE_SHOT_RPM` and `SINGLE_SHOT_HOOD`.
2. Put the made-up rows above in the file. Check `fetchShotParams` for a `ty` that's exactly in the table, one halfway between two rows, and one off each end.
3. Break the file on purpose (delete a bracket), deploy, and check that the robot still starts and shows "SINGLE SHOT".

<a name="shot-tuner"></a>
#### Filling the table: the shot tuner

The real numbers come from testing shots on the field. That's done with a **shot tuner** that runs in **Pedro's AutoTune web page**, the same page used to tune Pedro Pathing. It's a robot-hosted page: connect a laptop to the robot's Wi-Fi and open `http://192.168.43.1:10158`. AutoTune's source code is at [github.com/Pedro-Pathing/AutoTune](https://github.com/Pedro-Pathing/AutoTune).

The shot tuner wasn't written by hand. **It has already been generated with AI**, from the prompt in [Appendix C](#appendix-c): `pedroPathing/Procedures/ShotTableTuner.java`, registered in `pedroPathing/Tuning.java`. It needs the Shooter, Hood, Gate, Limelight and Turret tracking to work (Tasks 2–6) before it does anything useful. What it does:

1. **The web page asks for an RPM and a hood position.** The first time it suggests `MIN_LAUNCH_RPM` and `HOOD_HOME`. After that, it starts from the last numbers you tried. The page won't accept an RPM above 6000, or a hood position outside `HOOD_MIN` to `HOOD_MAX`.
2. **A short test runs on the robot.** The turret tracks the target, and the flywheel and hood go to those settings. The Driver Station shows `ty`, the live RPM, and whether the turret is locked. When everything is steady, the operator presses a gamepad button to fire **one** ball, then presses Stop on the web page. The test hands back the `ty` at the moment of the shot.
3. **The web page asks whether it scored.** If yes, it keeps the row (`ty`, RPM, hood). If no, it asks for new numbers and tries again at the same spot.
4. **Move to the next spot and repeat.** Aim for 5 to 7 spots, from closest to farthest.
5. **When finished, the page shows the whole table as JSON.** Paste it into `shot_table.json`, commit, and deploy. A backup copy is also saved on the robot as `/sdcard/FIRST/shot_table_tuned.json`, in case the page gets closed by mistake.

---

<a name="task-9"></a>
### Task 9: ShootingCommandsFactory (`commands/ShootingCommandsFactory.java`)

This is a **factory class**: a class of static methods that **make** commands. It has no fields and is never created with `new`. Each method gets the parts it needs from `Robot.getInstance()` and returns a new `Command`. See Appendix A.7.

`Robot`'s parts (shooter, turret, hood, Limelight, gate and shot table) must be reachable from here, as public fields or getters (Task 10).

Only commands that combine **several** subsystems go here. The single-subsystem commands were built in Tasks 2–6; this class just uses them.

#### Building blocks

**Method `readyToFire()`** returns true only if **all three** are true:
- the turret is aimed (`turret.isAimed()`)
- the flywheel is ready (`shooter.isFlywheelReady()`)
- the hood is at its target (`hood.isAtTarget()`)

**`aimShotCommand()`** returns a command that runs every loop until cancelled. *(Steps 4–5)* Every loop:
1. If the turret is **not** locked, do nothing this loop. The flywheel and hood keep their last settings.
2. *Local variable:* `shot` = the shot table's `fetchShotParams` for the Limelight's `getFilteredTy()`.
3. Call the shooter's `setRPM` with the bigger of `shot.rpm` and `MIN_LAUNCH_RPM`.
4. Call the hood's `setPosition(shot.hood)`.

It requires the shooter and the hood.

**`createFeedBallsCommand()`** returns a `sequential` of: *(Steps 6–8)*
1. `waitUntil` `readyToFire()` is true. *(Step 6)*
2. `gate.openCommand()`. *(Step 7)*

The gate then **stays open** until `homeCommand()` closes it, so the balls feed one after another. *(Step 8)*

#### Putting them together

**`shootCommand()`** returns this tree (see section 3.1):

- `sequential` of:
  1. `parallel` of `gate.closeCommand()` and `shooter.spinUpCommand()` *(Step 1)*
  2. `parallel` of: *(Steps 2–8)*
     - `turret.trackCommand()`
     - `aimShotCommand()`
     - `createFeedBallsCommand()`

**`homeCommand()`** returns this tree (see section 3.2): *(Step 9)*

- `sequential` of:
  1. `gate.closeCommand()`
  2. `parallel` of `shooter.idleCommand()`, `hood.homeCommand()` and `turret.homeCommand()`

Every command in the home tree is a **set-state** command, so it puts each part in a known state by itself. It doesn't depend on any `end` step having run.

**`autoShootCommand(double seconds)`** returns this tree (see section 3.3):

- `sequential` of:
  1. `race` of `shootCommand()` and `waitMs` for `seconds` × 1000 milliseconds
  2. `homeCommand()`

**Check your work:**
1. With the turret tracking (from the Task 6 test), schedule `aimShotCommand()` too. The RPM and hood should change as you drive closer and farther.
2. Test `homeCommand()` on its own.
3. Test the full `shootCommand()` (Task 10).
4. In a test auto, schedule `turret.turnToCommand(angle)` followed by `autoShootCommand(3)`. The turret should turn, lock on, shoot for about 3 seconds, and then put everything home.

---

<a name="task-10"></a>
### Task 10: Wiring it together

`Robot` only creates the parts and binds the buttons. No command logic goes here.

**`controls/Bindings.java`**
- Add `getDriverLeftTriggerButton()`. It returns a `Button` that counts as pressed when the driver's left trigger is more than 0.5. Copy the pattern of the other button methods.
- Add buttons for the driver's dpad down, left and right, such as `getDriverDpadDown()`, following the same pattern. Dpad up isn't used: there's no front preset.

**The TeleOp controls** (all on the driver's gamepad, gamepad 1, for now):

| Control | Does |
|---|---|
| Left stick | Drive and strafe |
| Right stick X | Turn |
| Right trigger | Speed boost (65% at rest, 100% fully pressed) |
| Right bumper | Intake on/off |
| Left bumper | Spit out on/off |
| **Left trigger, hold** | Shoot: spin up, track, aim, and feed balls when ready |
| **Left trigger, let go** | Home: close the gate, idle the flywheel, home the hood and turret |
| Dpad down | Turret to the back (0°, home) |
| Dpad left / right | Turret to the robot's left / right side |

**`globals/Robot.java`**
- **Fields:** add public fields for the shooter, turret, hood, Limelight, gate and shot table.
- **In `init`**, steps:
  1. Create the Limelight **once**.
  2. Create the turret, passing it the Limelight.
  3. Create the shooter, hood and gate, and load the shot table with `ShotTable.fromAsset(...)`. Add one line to the Driver Station **log** (`telemetry.log()`, which stays on screen) with the alliance, its pipeline, and the shot table's mode: "SINGLE SHOT" if `isSingleShot()` is true (no rows, or the file is missing or broken), otherwise the number of rows.
  4. Switch the Limelight pipeline: red pipeline if `ALLIANCE_COLOR` is red, otherwise blue. `ALLIANCE_COLOR` must already be set by the OpMode (see "Red and blue OpModes" below).
  5. Schedule the `periodic()` commands for the shooter, turret and Limelight, next to `drive.periodic()`. Do this for **both** TeleOp and auto.
- **In `bindCommands`** (TeleOp only):
  1. *Local variables:* `shoot` = `ShootingCommandsFactory.shootCommand()` and `home` = `ShootingCommandsFactory.homeCommand()`. Make each **once**, so the button cancels the same command it scheduled.
  2. Get the driver left trigger button once.
  3. **When pressed** (use the version that takes plain code, not a command): cancel `home`, then schedule `shoot`.
  4. **When released**: cancel `shoot`, then schedule `home`.
  5. Bind the driver's dpad down, left and right, **when pressed**, to `turret.presetCommand(...)` with the back, left and right preset angles.

**Red and blue OpModes.** The alliance is chosen by **which OpMode the drive team picks** on the Driver Station. There's a red and a blue version of each:

| Driver Station name | Sets `ALLIANCE_COLOR` to |
|---|---|
| Blue TeleOp | `BLUE` |
| Red TeleOp | `RED` |
| Blue Auto | `BLUE` |
| Red Auto | `RED` |

- **Don't copy the whole OpMode twice.** Keep all the logic in one shared TeleOp class and one shared auto class. The red and blue versions are tiny classes that only say which alliance they are. The shared class asks "which alliance am I?" and sets `ALLIANCE_COLOR` **before** calling `Robot.init`, so the pipeline gets switched to the right one.
- **Pair each auto with its TeleOp.** The existing auto already uses `preselectTeleOp` in its `@Autonomous` annotation. Set Red Auto to preselect Red TeleOp, and Blue Auto to preselect Blue TeleOp, so the drive team can't pick the wrong one after auto.
- **Auto paths may need mirroring.** If the red and blue autos drive mirrored paths, any turret angles in them (for `turnToCommand`) may need mirroring too.

**The shared TeleOp and auto OpModes** (`opmodes/IvyManualOpMode.java` and `opmodes/IvyAutoOpMode.java`, both `abstract`)
- Inside the main loop, every time through:
  1. Call `Bindings.update()` (TeleOp). Without it, the trigger and dpad are never noticed.
  2. Call `Scheduler.execute()`.
  3. Call `telemetry.update()`. Without it, nothing added to telemetry ever appears on the Driver Hub, and every "check telemetry" test in this guide shows nothing.

**Auto routines** schedule commands from `ShootingCommandsFactory` and the subsystems directly, with no buttons. Every auto should end with the turret home (section 3.5).

**The auto stub** (in the shared `IvyAutoOpMode`, so Blue Auto and Red Auto both run it, each with its own pipeline) is a `sequential` of:
1. `turret.turnToCommand(AUTO_TURRET_START_DEG)`, so the goal is in the camera's view.
2. `autoShootCommand(AUTO_SHOOT_SECONDS)`: shoot for that long, then put everything home.
3. **Park:** move left, then forward, then left again.
   - If `AUTO_USE_PEDRO` is true, it uses Pedro Pathing and the OTOS. It tells Pedro the robot is at (0, 0) facing forward, then follows three straight lines (`Paths.line`) with `drive.followCommand(path)`, `AUTO_LEFT_1_IN`, `AUTO_FORWARD_IN` and `AUTO_LEFT_2_IN` inches long. In Pedro, x is forward and y is left.
   - If it's false, it uses timers instead: `drive.driveTimedCommand(forward, strafe, seconds)` at `AUTO_TIMED_POWER` for `AUTO_LEFT_1_S`, `AUTO_FORWARD_S` and `AUTO_LEFT_2_S` seconds.

All of these numbers are in `Constants.java` and are made up until tested. Both alliances move **left**; if the red side of the field is a mirror image, red may need to move right instead.

**Clean-up:** once this works, delete the empty `AutoShootCommand.java` and `ManualShoot.java`, along with the other legacy command classes.

**Check your work:**
1. Hold the trigger with the target in view. The turret should lock on, the flywheel should speed up, the hood should move, and then the gate should open and stay open.
2. Let go. The gate closes, the flywheel coasts (or drops to idle), and the turret and hood go home. Telemetry should show the turret mode as `HOLD`, not `TRACK`.
3. Press again quickly while it's homing. It should go straight back to shooting.
4. Press and release several times in a row. It should behave the same every time. This checks that re-scheduling the same `shoot` and `home` objects works.
5. With the trigger released, press each dpad direction. The turret should turn to that preset. Then hold the trigger: it should lock on from there.
6. Hold the trigger with the target **out** of view. The turret should stay still. Press the dpad direction that points at the target: it should turn there and lock on. While locked, the dpad should do nothing.
7. Run auto, then start TeleOp **without** turning the robot off. Telemetry should show the turret's real angle, not 0, if it isn't at home.

---

<a name="tuning"></a>
## 8. Tuning order

The [tuning guide](tuning_guide.md) walks through each of these steps with the tuning OpModes.

- [ ] Find the servo numbers (`GATE_*`, `HOOD_*`) with the servo tuning OpMode.
- [ ] Limelight: set up the pipelines and crosshair (`limelight_setup.md`).
- [ ] Turret: use the calibration OpMode (Task 7) to check `TURRET_TICKS_PER_DEG`, the limits, and the side preset signs.
- [ ] Limelight: confirm the sign of `tx`, and check that `ty` changes smoothly as you drive closer and farther.
- [ ] Flywheel: find `KS` and `KV` with Flywheel Tuning, then `KP` once the Shooter class works.
- [ ] Shot table: use the shot tuner at 5–7 spots on the field. Paste its JSON into `shot_table.json`, commit and deploy. Then set `MIN_LAUNCH_RPM` to the lowest RPM in the table (`getMinRpms()`).
- [ ] Set `FLYWHEEL_RPM_TOLERANCE` tight enough for consistent shots.
- [ ] Try `FLYWHEEL_IDLE_RPM` at 0 first. Only raise it if spin-up is too slow, and check the battery after a full practice match.
- [ ] Once the hood servo is chosen, replace the `isAtTarget()` stub.

---

<a name="later"></a>
## 9. Later improvements

These aren't needed to get shooting working. Try them if testing shows a need.

- **Automatic search.** If the target isn't in view, the turret could look for it on its own. It would first go back to where it last saw the target, then sweep back and forth across its range. This needs search states inside `TRACK`, so only add it if the dpad presets aren't enough.
- **Close the gate between shots.** If the flywheel loses too much speed when balls feed back to back, change `createFeedBallsCommand` into a **loop** of a sequential of four steps: wait until ready, open the gate, wait until **not** ready, close the gate. Each ball then waits for the flywheel to recover. A related option is closing the gate whenever the turret loses its lock, so no ball fires while it's off target.
- **Bulk reads.** Each encoder read is a separate trip to the hub. The hub can read everything at once each loop ("bulk caching"), which makes loops faster and tracking smoother. Test with Pedro's driving afterwards, to check nothing changes.
- **Camera delay correction.** Each frame is a little old by the time the code sees it, and the turret may have moved since. Remembering the turret's angle when the frame was taken, rather than using the current angle, aims more precisely while the turret is moving.
- **Smarter starting angle.** Use Pedro's robot position to work out where the goal is, and point the turret there automatically instead of using a preset.
- **Shooting while moving.** Lead the shot to account for the robot's own speed.

---

<a name="appendix-a"></a>
## Appendix A – Example code for the patterns

These examples show **how** the patterns in this design look in Java. They are **not** complete classes. Use them as a guide while you write the tasks.

The motor and servo code uses the FTC SDK's classes (`DcMotorEx`, `DcMotor`, `Servo`). PID uses Pedro Pathing's `PIDController` (`com.pedropathing.controllers.PIDController`). The Limelight calls match the FTC SDK's `SensorLimelight3A` sample.

<a name="a1"></a>
### A.1 A mode enum, and a periodic that acts on it (Turret)

```java
public class Turret {

    // The two things the turret can be doing.
    public enum TurretMode { HOLD, TRACK }

    // Fields: what the turret remembers between loops.
    private TurretMode mode = TurretMode.HOLD;
    private double targetDeg;
    private double lastFrameTime = Double.NaN;
    private boolean seenTarget = false;
    private final ElapsedTime sinceSeen = new ElapsedTime();

    // Changing the mode is just setting fields. Nothing moves yet;
    // periodic() does the moving on the next loop.
    public void startTracking() {
        mode = TurretMode.TRACK;
        seenTarget = false;
        // targetDeg is NOT changed: look where we're already pointing.
    }

    public void hold() {
        mode = TurretMode.HOLD;
        targetDeg = getAngleDeg();
    }

    // periodic() runs every loop and does the work for the current mode.
    public Command periodic() {
        return Command.build()
            .setExecute(() -> {
                // 1. Only TRACK mode changes the target.
                if (mode == TurretMode.TRACK) {
                    updateTrackingTarget();
                }

                // 2. Both modes: drive toward targetDeg, with the limits.
                double angle = getAngleDeg();
                // Pedro's PIDController takes the target and the ERROR.
                double power = pid.calculate(targetDeg, targetDeg - angle);
                power = Math.max(-TURRET_MAX_POWER, Math.min(TURRET_MAX_POWER, power));
                if (angle <= TURRET_MIN_DEG && power < 0) power = 0;
                if (angle >= TURRET_MAX_DEG && power > 0) power = 0;
                turretMotor.setPower(power);

                // 3. Telemetry.
                Robot.getInstance().telemetry.addData("Turret mode", mode);
                Robot.getInstance().telemetry.addData("Turret angle", angle);
                Robot.getInstance().telemetry.addData("Turret target", targetDeg);
            });
            // No .requiring(...): nothing should ever interrupt periodic.
    }
}
```

A `switch` statement also works well once there are more than two modes:

```java
switch (mode) {
    case HOLD:
        // nothing to change
        break;
    case TRACK:
        updateTrackingTarget();
        break;
}
```

<a name="a2"></a>
### A.2 A set-state command (finishes right away, or waits)

```java
// Instant: sets the state and finishes immediately.
public Command spinUpCommand() {
    return Command.build()
        .setStart(() -> setRPM(MIN_LAUNCH_RPM))
        .setDone(() -> true)          // finish right after start
        .requiring(this);
}

// Waits: sets the state, then finishes once the turret has arrived.
public Command turnToCommand(double deg) {
    return Command.build()
        .setStart(() -> setTargetAngle(deg))
        .setDone(this::atTarget)      // ask every loop: are we there yet?
        .requiring(this);
    // No setEnd: the turret keeps holding the angle after this finishes.
}

public Command homeCommand() {
    return turnToCommand(TURRET_HOME);
}
```

<a name="a3"></a>
### A.3 A while-running command, and a setting command

```java
// While-running: changes the mode on start, changes it back on end.
public Command trackCommand() {
    return Command.build()
        .setStart(this::startTracking)
        // No setDone: it runs until something cancels it.
        .setEnd(endCondition -> hold())   // REQUIRED: stop tracking when cancelled
        .requiring(this);
}

// Setting command: changes a value, takes control of nothing.
public Command presetCommand(double deg) {
    return Command.build()
        .setStart(() -> usePreset(deg))
        .setDone(() -> true);
    // No .requiring(...) on purpose: requiring the turret would
    // interrupt trackCommand while the driver is shooting.
}
```

<a name="a4"></a>
### A.4 When a number is the state (Shooter)

The flywheel doesn't need an enum. Its whole state is one number:

```java
private double targetRPM = FLYWHEEL_IDLE_RPM;

public void setRPM(double rpm) { targetRPM = rpm; }   // field on the LEFT of =
public void idle()             { targetRPM = FLYWHEEL_IDLE_RPM; }

public Command periodic() {
    return Command.build()
        .setExecute(() -> {
            double power = 0;
            if (targetRPM > 0) {
                double feedforward = FLYWHEEL_KS + FLYWHEEL_KV * targetRPM;
                double feedback    = FLYWHEEL_KP * (targetRPM - getCurrentRPMs());
                power = (feedforward + feedback) * FLYWHEEL_NOMINAL_VOLTAGE / battery.getVoltage();
            }
            power = Math.max(0, Math.min(1, power));   // never negative: coast, don't brake
            flywheelMotor.setPower(power);
        });
}
```

<a name="a5"></a>
### A.5 A static field that survives between OpModes

```java
public class Turret {
    // static: one value shared by the whole class, kept until the app restarts.
    private static boolean encoderZeroed = false;

    public Turret(HardwareMap hardwareMap, Limelight limelight) {
        this.limelight = limelight;
        turretMotor = hardwareMap.get(DcMotorEx.class, TURRET_MOTOR);
        turretMotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);

        boolean isAuto = Constants.OP_MODE_TYPE == Constants.OpModeType.AUTO;
        if (isAuto || !encoderZeroed) {
            // The ONLY place the turret encoder is reset. The turret must be at home right now.
            turretMotor.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
            encoderZeroed = true;
        }
        // We do our own control, but the encoder still counts in this mode.
        turretMotor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);

        targetDeg = getAngleDeg();        // hold where we are; don't swing home
    }
}
```

<a name="a6"></a>
### A.6 Using each camera frame only once

```java
private void updateTrackingTarget() {
    boolean seesTarget = limelight.hasValidTarget();
    double frameTime = limelight.getFrameTime();

    // Only act on a NEW frame that shows the target.
    if (seesTarget && frameTime != lastFrameTime) {
        lastFrameTime = frameTime;
        double wanted = wrap(getAngleDeg() + limelight.getTx());
        inRange = wanted >= TURRET_MIN_DEG && wanted <= TURRET_MAX_DEG;
        targetDeg = limit(wanted);       // out of reach: wait at the nearest limit
        seenTarget = true;
        sinceSeen.reset();
    }
    // Otherwise: same frame as last time, or no target.
    // Leave targetDeg alone, so the turret stays at its last aim.
}

public boolean isLocked() {
    return mode == TurretMode.TRACK
        && seenTarget
        && sinceSeen.seconds() < LOST_TIMEOUT_S;
}
```

<a name="a7"></a>
### A.7 A factory that builds command trees

```java
import static com.pedropathing.ivy.commands.Commands.*;
import static com.pedropathing.ivy.groups.Groups.*;

public final class ShootingCommandsFactory {

    private ShootingCommandsFactory() {}   // never created with new

    public static Command shootCommand() {
        Robot r = Robot.getInstance();
        return sequential(
            parallel(r.gate.closeCommand(), r.shooter.spinUpCommand()),
            parallel(
                r.turret.trackCommand(),
                aimShotCommand(),
                createFeedBallsCommand()
            )
        );
    }

    public static Command homeCommand() {
        Robot r = Robot.getInstance();
        return sequential(
            r.gate.closeCommand(),
            parallel(
                r.shooter.idleCommand(),
                r.hood.homeCommand(),
                r.turret.homeCommand()
            )
        );
    }

    public static Command createFeedBallsCommand() {
        Robot r = Robot.getInstance();
        return sequential(
            waitUntil(ShootingCommandsFactory::readyToFire),
            r.gate.openCommand()
        );
    }

    public static boolean readyToFire() {
        Robot r = Robot.getInstance();
        return r.turret.isAimed()
            && r.shooter.isFlywheelReady()
            && r.hood.isAtTarget();
    }
}
```

This needs `Robot`'s parts to be reachable from outside `Robot` (public fields, as here, or getters).

<a name="a8"></a>
### A.8 Picking the closest tag, and sticking with it (Limelight)

```java
import com.qualcomm.hardware.limelightvision.LLResultTypes;

// Called from periodic() once there's a new, valid frame.
private void pickTag(List<LLResultTypes.FiducialResult> tags) {
    LLResultTypes.FiducialResult biggest = null;
    LLResultTypes.FiducialResult current = null;

    for (LLResultTypes.FiducialResult tag : tags) {
        if (biggest == null || tag.getTargetArea() > biggest.getTargetArea()) {
            biggest = tag;                       // biggest in the image = closest
        }
        if (tag.getFiducialId() == tagId) {
            current = tag;                       // the tag we were already using
        }
    }

    // Stick with the current tag unless another looks clearly bigger.
    LLResultTypes.FiducialResult chosen = biggest;
    if (current != null
            && biggest.getTargetArea() < current.getTargetArea() * TAG_SWITCH_AREA_RATIO) {
        chosen = current;
    }

    // A different tag, or an old smoothed value: restart the smoothing.
    if (chosen.getFiducialId() != tagId || sinceSeen.seconds() > LOST_TIMEOUT_S) {
        hasTy = false;
    }
    tagId = chosen.getFiducialId();
    tx = chosen.getTargetXDegrees();
    ty = chosen.getTargetYDegrees();
    area = chosen.getTargetArea();
    hasTarget = true;
    sinceSeen.reset();
}
```

`getFiducialId()`, `getTargetXDegrees()` and `getTargetYDegrees()` are used in the FTC SDK's own Limelight sample (`SensorLimelight3A`). Check that `getTargetArea()` exists on `FiducialResult` too; the sample uses it on other result types.

---

<a name="appendix-b"></a>
## Appendix B – Loop by loop

These tables show what the turret and flywheel periodics do, one loop at a time. Each loop is about 20 milliseconds. To keep the numbers simple, the camera sends a new frame every **other** loop.

### B.1 Turret: trigger pressed with the target in view

The turret is pointing at 10°. The target is at 40°, so the camera sees it 30° to the right.

| Loop | Mode | New frame? | Camera `tx` | Turret angle | `targetDeg` | What periodic does | `isLocked()` | `isAimed()` |
|---|---|---|---|---|---|---|---|---|
| 0 | HOLD | – | – | 10 | 10 | Holds at 10 | false | false |
| 1 | **TRACK** (trigger pressed) | yes | +30 | 10 | **40** | New frame: target = 10 + 30. Drives toward 40. | true | false |
| 2 | TRACK | **no** (same frame) | +30 | 16 | 40 | Same frame: **ignores it**. Without this, target would become 16 + 30 = 46. | true | false |
| 3 | TRACK | yes | +18 | 22 | 40 | New frame: target = 22 + 18 = 40. | true | false |
| ... | | | | | | | | |
| 9 | TRACK | yes | +1 | 39 | 40 | Nearly there. | true | false |
| 10 | TRACK | no | +1 | 39.4 | 40 | Within 1.5° of target. | true | **true** |
| 11 | TRACK | no target (camera blocked) | – | 39.8 | 40 | No new frame: keeps aiming at 40. | true (0.02 s since seen) | true |
| 24 | TRACK | no target | – | 40 | 40 | Still blocked for 0.28 s: holds at 40. | **false** (over 0.25 s) | false |
| 25 | TRACK | yes | 0 | 40 | 40 | Target back: locked again. | true | true |

*Note:* to keep the table simple, each frame here shows exactly where the turret is pointing right now. A real frame is a moment old, so while the turret is turning fast its target can be off by a few degrees. It settles as the turret slows down near the target, because `tx` gets small. Correcting for the delay is listed in Later improvements.

### B.2 Flywheel: from trigger press to steady speed

`MIN_LAUNCH_RPM` is 2400. The shot table says 2900 RPM for this distance. `FLYWHEEL_IDLE_RPM` is 0.

| Loop | What happened | `targetRPM` | Actual RPM | Power | `isFlywheelReady()` |
|---|---|---|---|---|---|
| 0 | Idle | 0 | 0 | 0 (coasting) | false |
| 1 | Trigger pressed: `spinUpCommand` | 2400 | 0 | 1.0 (feedforward + a big correction, capped at 1) | false |
| 5 | Spinning up | 2400 | 1500 | 1.0 | false |
| 10 | Turret locks: `aimShotCommand` sets the table speed | **2900** | 2300 | 1.0 | false |
| 20 | Nearly there | 2900 | 2860 | 0.79 | **true** (within 50) |
| 21 | Turret aimed, hood ready → **gate opens** | 2900 | 2870 | 0.78 | true |
| 23 | Ball hits the wheel | 2900 | 2700 | 0.98 (correction adds power) | false |
| 28 | Recovered | 2900 | 2890 | 0.77 | true |
| 40 | Trigger released: `idleCommand` | **0** | 2890 | **0** (coasting down) | false |

With the gate staying open, the next ball may arrive while the wheel is still recovering, like at loop 23. If that makes shots inconsistent, that's when to try **closing the gate between shots** (section 9).

---

<a name="appendix-c"></a>
## Appendix C – Prompt for generating the shot tuner

**This prompt has already been used**: it produced `pedroPathing/Procedures/ShotTableTuner.java`. It's kept here in case the tuner ever needs to be regenerated, for example after big changes to the subsystems.

Use it with an AI coding assistant (for example, Claude Code) that can read and edit the repo.

Review what it writes like any other code: read it, build it, test it, and open a pull request.

Copy everything in the box:

````text
You are helping an FTC robotics team (high school students who are new to programming) add a
"shot table tuner" to their robot code. Read carefully, follow the team's existing patterns,
and don't invent APIs.

## The repo
- GitHub: STMARobotics/ftc-byte-biobuzz. Robot code is in TeamCode/src/main/java/org/firstinspires/ftc/teamcode.
- Design docs are in TeamCode/docs. Read turret_shoot_command.md first, especially:
  section 2 "Key ideas", Task 4 (Limelight), Task 5 (Shooter), Task 6 (Turret), Task 8 (ShotTable,
  including "Filling the table: the shot tuner"), and Appendix A (example code).
- Libraries: Ivy command library (com.pedropathing.ivy), Pedro Pathing with its AutoTune tuning
  library (com.pedropathing:tuning, source at https://github.com/Pedro-Pathing/AutoTune), and the
  FTC SDK's own classes for motors, servos and the Limelight3A. The team no longer uses SolversLib:
  don't add or use anything from it.

## What already exists (use these; don't rewrite them)
- subsystems: Shooter (setRPM, idle, stop, getCurrentRPMs, isFlywheelReady, periodic), Hood (setPosition,
  hoodToHome, isAtTarget), Gate (open, close), Limelight (hasValidTarget, getFilteredTy,
  pipelineSwitcher, periodic), Turret (trackCommand, isLocked, isAimed, periodic).
- shooting/ShotTable: loads TeamCode/src/main/assets/shot_table.json and has fetchShotParams(ty) -> ShotParams(rpm, hood).
- globals/Constants: all tuning constants, BLUE_PIPELINE and RED_PIPELINE.
- Pedro AutoTune tuners in pedroPathing/Procedures (OtosTuner, MecanumTuner, ForesightTuner, Tests)
  and their registration in pedroPathing/Tuning.java with @Tuner static methods.
If any of these names differ in the actual code, use the actual code and tell me what differed.

## How Pedro AutoTune works
AutoTune is a web page hosted by the robot (http://192.168.43.1:10158). Its source code is at
https://github.com/Pedro-Pathing/AutoTune (package com.pedropathing.tuning.autotune, in
Tuning/src/main/java). Read Procedure.java, Inputs.java, TuningOpMode.java and Tuner.java there, and
the existing tuners in this repo's pedroPathing/Procedures, before writing anything. The API is:
- Procedure: extend it, call super(name, description), and implement run().
  Inside run() you can use:
  - inputs(title, description) to make a form. Add fields with .s(name) for text, .d(name) for
    decimals, .i(name) for whole numbers, .b(name) for yes/no, and .e(name, SomeEnum.class) for a
    choice from an enum. Fields can have .withDefault(value), and number fields can have .min(value)
    and .max(value), which the page enforces. awaitInputs(form) waits for the user; field.get() reads it.
  - confirmation(title, message) to show a message and wait for the user to continue.
  - runOpMode(opMode) to run a TuningOpMode<T> on the robot and get back its T result. It shows the
    OpMode's name and description and waits for the user to confirm before starting.
  - result(name, value) to show a result, code(Procedure.Language.JSON, text) to show text to copy
    (Language also has JAVA and KOTLIN), and abort(message) to stop with a message.
- TuningOpMode<T>: extend it, call super(name, description, canStop), and implement
  runTuningOpMode(), which returns T. It is a LinearOpMode, so it has hardwareMap, telemetry, gamepad1,
  waitForStart(), opModeIsActive(), isStopRequested() and sleep(). With canStop = true the web page
  shows a Stop button that stops the OpMode. Telemetry shows on the Driver Station, not on the page.
- Registration: a static method with no parameters, annotated @Tuner (optionally @Tuner(name = "...")),
  whose declared return type is exactly Procedure. AutoTune finds these in any class. Put ours in
  pedroPathing/Tuning.java next to the existing ones, for consistency.
Only use what is in the AutoTune source and the existing tuners. Don't guess at other methods. If
something can't be done with this API, stop and ask.

## What to build
1. A Procedure called "Shot Table Tuner" in pedroPathing/Procedures/ShotTableTuner.java,
   registered with a @Tuner method in pedroPathing/Tuning.java.
2. A TuningOpMode for one test shot, in the same file or its own file.

## The tuner's flow
1. Ask which alliance with an enum field: .e("Alliance", Constants.AllianceColor.class). The test
   shot uses it to pick the Limelight pipeline.
2. Repeat for each shooting spot:
   a. Ask for RPM (.d, with .min(0) and .max(the highest RPM already in the shot table + 500)) and
      hood position (.d, with .min(HOOD_MIN) and .max(HOOD_MAX)). Default them to what the CURRENT
      ShotTable gives for the last measured ty (on the first round, use the table's middle row).
   b. Run the test-shot OpMode with that RPM and hood. It returns the ty at the moment of the shot,
      or null if no shot was fired.
   c. If null, say so with confirmation(...) and go back to step a.
   d. Ask "Did it score?" with a .b field. If yes, keep the row {ty, rpm, hood}. If no, go back to
      step a at the same spot.
   e. Ask "Tune another spot?" with a .b field. If no, finish.
3. When finished, show the number of rows with result(...), and show the full table with
   code(Procedure.Language.JSON, ...), in EXACTLY the format of shot_table.json described in Task 8 of
   turret_shoot_command.md ({"key": "ty", "rows": [{"ty": ..., "rpm": ..., "hood": ...}, ...]}),
   sorted by ty. The team will paste this into TeamCode/src/main/assets/shot_table.json, commit and
   deploy. Also save the same JSON on the robot as /sdcard/FIRST/shot_table_tuned.json, as a backup
   in case the web page is closed by mistake.

## The test-shot OpMode
- Set Constants.OP_MODE_TYPE to TELEOP and call Scheduler.reset() first.
- Create the Limelight, Turret (given the Limelight), Shooter, Hood and Gate the same way Robot does.
  Remember the Turret's encoder-zero rule (turret_shoot_command.md section 3.5): the instructions
  shown to the user must say "The turret must be at home if this is the first OpMode since the robot
  app started."
- Switch the Limelight pipeline for the chosen alliance.
- Schedule the periodic() commands for the Shooter, Turret and Limelight, and turret.trackCommand().
- Set the Shooter RPM and the Hood position to the values passed in. Keep the gate closed.
- Every loop: call Scheduler.execute(), and show on telemetry: filtered ty, target RPM, actual RPM,
  turret locked (yes/no), turret aimed (yes/no), hood at target (yes/no), and "READY" when the
  turret is aimed AND the flywheel is ready AND the hood is at target.
- When the operator presses gamepad1 A while READY: record the filtered ty, open the gate for
  GATE_SINGLE_SHOT_MS milliseconds (add this to Constants with a "TUNE" comment, starting at 300),
  then close it. Pressing A when not READY does nothing except show "Not ready" on telemetry.
- Allow only one shot per test. After the shot, telemetry says "Shot fired. Press Stop on the web page."
- Use canStop = true. When stopped: close the gate, set the Shooter to idle, set the turret to hold,
  and return the recorded ty (or null if no shot was fired). Do the cleanup in a finally block so it
  also happens if the OpMode is interrupted.

## Rules
- Follow the conventions in turret_shoot_command.md section 1 (commands from Command.build() or Ivy
  helpers, no new command classes, naming rule, etc.).
- Don't change how Shooter, Hood, Gate, Limelight, Turret or ShotTable behave. If you must add a
  small method to one of them (for example, a getter), say exactly what you added and why.
- Keep the code simple and well commented. New programmers will read it.
- Flywheel and hood safety: use the .min/.max limits described in the flow, so the page itself
  rejects unsafe numbers.
- Make sure it builds. If you can't build it, say so.

## When you're done, tell me
1. Every file you created or changed.
2. Any API you weren't sure about, and how you checked it.
3. Step-by-step instructions for the drive team to use the tuner on the field.
````

**After the AI finishes:** check that the tuner shows up in the AutoTune page next to Pedro's tuners. Then try it at one spot before doing a whole table.

