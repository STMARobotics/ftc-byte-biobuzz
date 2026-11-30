# Turret Shoot Command – Design for `ftc-byte-biobuzz`

Design for the turret shooter's commands, fitted to the current code in `STMARobotics/ftc-byte-biobuzz`. That code uses Ivy `com.pedropathing.ivy:pedro:1.1.1`, SolversLib hardware wrappers, a `Robot` singleton and custom `Bindings` / `Button` classes.

**What it does:**
- **While the operator holds the right trigger**, the robot spins up the flywheel and finds the target with the turret and Limelight. It locks on, sets flywheel speed and hood angle from a lookup table, then opens the gate once everything is ready. The gate stays open, so the balls shoot one after another.
- **When the trigger is released**, the gate closes, the flywheel drops to idle, and the hood and turret go home.
- **The operator's dpad** points the turret at a preset direction, so it can find the target quickly without sweeping.
- **In autonomous**, the same commands are scheduled by the auto routine instead of a button.

---

## 1. How this fits the existing code

| Design piece | Where it lives |
|---|---|
| Flywheel | `subsystems/Shooter.java` – has **modes** (idle, spin-up, hold RPM) |
| Turret | `subsystems/Turret.java` – has **modes** (hold, home, track). It is given the Limelight. |
| Hood | `subsystems/Hood.java` – its own class, moved out of `Turret`. Servo details are stubbed for now. |
| Limelight | `subsystems/Limelight.java` – also keeps a smoothed `ty` |
| Gate | `subsystems/Gate.java` |
| Limelight `ty` → RPM and hood | `subsystems/ShotTable.java` (new) |
| Commands that use one subsystem | Methods on that subsystem, e.g. `gate.openCommand()`, `turret.trackCommand()` |
| Commands that combine subsystems | `commands/ShootingCommands.java` (new factory class) |
| Trigger and dpad bindings | `globals/Robot.java`, using `controls/Bindings` + `Button` |
| Auto use | Auto OpModes schedule commands from `ShootingCommands` directly |

**Conventions this design follows:**

- **Commands are made with `Command.build()` or Ivy's helpers, not by writing classes that implement `Command`.** The Ivy docs recommend this, and save command classes for commands that must remember changing data. The old command classes in `commands/` are legacy and will be deleted.
- **A command that uses one subsystem is a method on that subsystem**, returned with `.requiring(this)`, like `drive.driveForward()` today.
- **Commands that combine several subsystems are made by static methods in a factory class**, `commands/ShootingCommands`. It *makes* commands but isn't one, so its name doesn't end in "Command".
- **`Robot` only creates the parts and binds buttons.** No command logic goes there.
- **Naming rule:** a method that **does** something right now is a verb, like `open()`. A method that **returns a command** to do it later ends in `Command`, like `openCommand()`.
- Shooting is on the **operator** right trigger, because the driver right trigger already controls drive speed.

Problems in the current code, and how to fix them, are in a separate doc: `potential_issues.md`.

---

## 2. Key ideas

### 2.1 Subsystems with modes

The turret and the flywheel each have a **mode**, stored in an enum field. Commands don't drive their motors directly. A command just **puts the subsystem in a mode**, and the subsystem's **periodic** command, which runs every loop, does the work for whatever mode it's in.

- **Turret modes:** `HOLD` (stay at the current target angle), `HOME` (go to home), `TRACK` (find the target, then follow it).
- **Flywheel modes:** `IDLE` (run at idle speed, or coast if idle speed is 0), `SPIN_UP` (feedforward only, to get fast quickly), `HOLD_RPM` (feedforward plus correction, to hold an exact speed).

Why this works well:
- All the motor control lives in one place, so safety rules like the turret's angle limits apply **no matter what mode it's in**.
- Any command, in TeleOp or auto, can use tracking just by setting the mode.
- Questions like "is the turret locked on?" have a natural home on the subsystem.

### 2.2 Two kinds of commands

| Kind | What it does | Examples | Use it for |
|---|---|---|---|
| **Set-mode command** | Puts the subsystem in a mode. The mode **stays** after the command finishes, until something else changes it. Usually instant. Some also wait until the subsystem arrives, like `turret.homeCommand()`. | `shooter.spinUpCommand()`, `shooter.idleCommand()`, `turret.homeCommand()`, `gate.closeCommand()` | Things that should stick: going home, toggles |
| **While-running command** | Puts the subsystem in a mode when it **starts**, and puts it back in its **end** step. The mode only lasts while the command runs. | `turret.trackCommand()` | Hold-to-do actions, so the mode can't outlive the command |

**Toggles use set-mode commands.** A toggle is one instant command that asks the subsystem "what mode are you in?" and moves it to the **next** mode. The choice comes from the subsystem's real mode, not from how many times a button was pressed. That way two buttons controlling the same mechanism can never get out of sync.

**Setting commands are a third, small kind.** `turret.presetCommand(angle)` (the dpad) doesn't take control of the turret or change its mode. It changes a **setting** the turret uses: where to start looking for the target. Because it doesn't take control, it has **no** requirement. If it required the turret, pressing the dpad while shooting would interrupt tracking.

### 2.3 How a command ends

Ivy runs a command's **end** step in three situations:

1. **It finishes:** its **done** step returns true.
2. **It's cancelled:** something calls `cancel()` on it.
3. **It's interrupted:** a new command that requires the same subsystem is scheduled and takes over.

### 2.4 How the trigger starts and stops shooting

- **Trigger pressed:** cancel `home` (in case it's still running), then schedule `shoot`.
- **Trigger released:** cancel `shoot`, then schedule `home`.

Cancelling `shoot` should stop every command inside it, and `turret.trackCommand()` should then run its **end** step and set the turret back to `HOLD`. Ivy's docs don't spell out how a cancelled group treats the commands inside it, so test this (Task 9 has a check).

**Cleanup never depends on `end` alone.** `home` is built only from **set-mode** commands, and it explicitly sets every part: gate closed, flywheel idle, hood home, turret home. So even if an `end` step were missed, `home` puts everything right. The `end` steps are a safety net for other ways a command can stop, like auto or another command taking over.

### 2.5 How the turret finds the target

While tracking, the turret is always in one of four **search states**:

| Search state | What the turret does | Moves to |
|---|---|---|
| `GO_TO_START` | Turns to the **start angle**: where it last saw the target, or else the last dpad preset, or else home. | `LOCKED` if it sees the target. `SWEEP` once it arrives without seeing it. |
| `LOCKED` | Follows the target using `tx`. | `LOST` when the target disappears. |
| `LOST` | Finishes turning to the **last place it saw the target** and waits there briefly. | `LOCKED` if it sees the target again. `SWEEP` after waiting `LOST_TIMEOUT_S` **after arriving**. |
| `SWEEP` | Sweeps back and forth across its whole range. | `LOCKED` as soon as it sees the target. |

Two details make this reliable:

- **Each camera frame is used only once.** The camera updates at a different rate than the robot loop, so the same `tx` reading can show up for two or three loops. Each Limelight result has a **timestamp**. The turret remembers the timestamp of the last frame it used and ignores the rest. Without this, the turret would add the same `tx` two or three times and overshoot.
- **The "lost" countdown only starts once the turret has arrived.** Near the angle limit, the turret may have to swing the long way around, close to a full turn, and the target leaves the camera view on the way. Counting from when it *arrives* stops the turret giving up halfway through the swing.

---

## 3. Command trees

Commands are combined with Ivy's groups:

- **sequential(...)**: runs its commands **one after another**. Each must finish before the next starts.
- **parallel(...)**: runs its commands **at the same time**. It finishes when *all* of them finish.
- **race(...)**: runs its commands at the same time, and stops them **all** as soon as **one** finishes.

### 3.1 The shoot tree (trigger held)

```mermaid
flowchart TD
    S["shoot<br/><b>sequential</b>"]
    S --> P0["1. <b>parallel</b>"]
    P0 --> GC["gate.closeCommand<br/><i>set-mode, instant</i>"]
    P0 --> SU["shooter.spinUpCommand<br/><i>set-mode, instant</i><br/>SPIN_UP to min RPM"]
    S --> P1["2. then <b>parallel</b>"]
    P1 --> T["turret.trackCommand<br/><i>while-running</i><br/>TRACK mode until cancelled"]
    P1 --> AIM["aimShot<br/><i>every loop</i><br/>when locked: table lookup → RPM and hood"]
    P1 --> F["feedBalls<br/><b>sequential</b>"]
    F --> R["wait until ready to fire"]
    F --> O["gate.openCommand<br/>(gate stays open)"]
```

How it maps to the shooting steps:

| Step | What happens | Where |
|---|---|---|
| 1. Start flywheel at minimum speed (feedforward) | Flywheel goes to `SPIN_UP` | `shooter.spinUpCommand()` |
| 2. Find the target | Turret goes to `TRACK`, turns to its start angle, then sweeps if needed | `turret.trackCommand()` + turret periodic |
| 3. Lock on | Turret sees the target and follows `tx`; `isLocked()` becomes true | turret periodic |
| 4. Set flywheel speed for the distance | Flywheel goes to `HOLD_RPM` at the table speed | `aimShot` |
| 5. Set hood for the distance | Hood moves to the table position | `aimShot` |
| 6. Wait until ready | Wait for turret aimed, flywheel at speed, hood in place | `feedBalls` |
| 7. Open gate | Gate opens | `feedBalls` |
| 8. Shoot | The gate **stays open** and balls feed one after another. `aimShot` keeps adjusting speed and hood. | – |
| 9. On release: stop and go home | See the home tree | `home` |

`feedBalls` finishes once the gate is open. The rest of the tree keeps running until the trigger is released. Closing the gate between shots is a possible later improvement (section 9).

### 3.2 The home tree (trigger released)

```mermaid
flowchart TD
    H["home<br/><b>sequential</b>"]
    H --> CG["1. gate.closeCommand<br/><i>set-mode, instant</i>"]
    H --> P["2. then <b>parallel</b>"]
    P --> SI["shooter.idleCommand<br/><i>set-mode, instant</i><br/>IDLE (coast if idle RPM is 0)"]
    P --> HH["hood.homeCommand<br/><i>finishes when hood is home</i>"]
    P --> TH["turret.homeCommand<br/><i>set-mode, finishes when turret is home</i>"]
```

The gate closes **first**, so no ball feeds while things move. Then the flywheel, hood and turret go home together.

**Why does `shoot` also close the gate, if `home` already did?** After a normal release it's already closed, and `gate.set(false)` does nothing when the gate is already closed, so it costs nothing. It keeps `shoot` safe on its own, without depending on what ran before it. For example, an auto routine might have opened the gate for something else, or a test OpMode might schedule `shoot` without `home`.

### 3.3 The auto shoot tree

In auto there's no trigger to release, so the shoot needs a time limit.

```mermaid
flowchart TD
    A["autoShoot(seconds)<br/><b>sequential</b>"]
    A --> RC["1. <b>race</b>"]
    RC --> SH["shoot"]
    RC --> W["waitMs(seconds)"]
    A --> HM["2. then home"]
```

The `race` runs `shoot` until the timer runs out, then stops it. `home` then puts everything away. Because `autoShoot` always ends with `home`, the turret is back at home when it finishes. See section 3.5 for why that matters.

### 3.4 All the commands

| Command | Lives in | Kind | Finishes when | Requires |
|---|---|---|---|---|
| `openCommand`, `closeCommand` | `Gate` | set-mode, instant | right away | gate |
| `homeCommand` | `Hood` | set position, waits | hood is at target | hood |
| `spinUpCommand` | `Shooter` | set-mode, instant | right away | shooter |
| `idleCommand` | `Shooter` | set-mode, instant | right away | shooter |
| `trackCommand` | `Turret` | while-running | cancelled (end → `HOLD`) | turret |
| `homeCommand` | `Turret` | set-mode, waits | turret is at home | turret |
| `holdCommand` | `Turret` | set-mode, instant | right away | turret |
| `presetCommand(angle)` | `Turret` | setting, instant | right away | **none** (see 2.2) |
| `aimShot` | `ShootingCommands` | runs every loop | cancelled | shooter, hood |
| `feedBalls` | `ShootingCommands` | sequential | gate is open | – (its gate command requires the gate) |
| `shoot`, `home` | `ShootingCommands` | groups | `shoot`: cancelled. `home`: when all parts are home. | – (the commands inside them do) |
| `autoShoot(seconds)` | `ShootingCommands` | group | time is up and everything is home | – |

Commands that run **at the same time** inside a tree never require the same part, so they never knock each other out.

### 3.5 Getting from auto to TeleOp

The turret's angle comes from its motor encoder, so the code needs to know which encoder count means "home". That's set by **resetting the encoder to 0 while the turret is at home**.

The hub keeps encoder counts from one OpMode to the next, as long as nothing resets them and the robot stays powered. So the turret only needs zeroing **once** after the robot turns on. After that, every OpMode can trust the count, even if the turret was left pointing somewhere else.

**How the code knows whether it's already zeroed:** the `Turret` class has a **static** true/false field, `encoderZeroed`. A static field belongs to the class, not to one object, so it keeps its value from one OpMode to the next until the robot app restarts.

This means TeleOp doesn't need to know whether **auto** ran, only whether **anything** has zeroed the turret since the app started:

| Situation | `encoderZeroed` when TeleOp starts | What TeleOp does |
|---|---|---|
| Match: auto, then TeleOp | true (auto set it) | Keeps the count |
| Practice: TeleOp first | false | Zeroes the encoder. **The turret must be at home.** |
| Practice: TeleOp again, without restarting | true | Keeps the count, even if the turret was left turned |
| Right after deploying new code, or restarting the robot app | false | Zeroes the encoder. **The turret must be at home.** |

**Watch out for the last row.** Deploying code from Android Studio restarts the robot app **without** turning off the hub. The flag goes back to false, but the turret may still be turned from the last test. **After deploying code or restarting the app, put the turret back at home before running any OpMode.**

**The rules:**
- **Auto always zeroes the turret.** At match setup the turret is placed at home, so this is the most reliable moment to set it.
- **TeleOp only zeroes the turret if `encoderZeroed` is false.** That happens when TeleOp is the first OpMode since the robot app started, such as at practice. In that case the turret must be placed at home first.
- **Every auto should still end with `home`**, or with `autoShoot`, which ends with `home`, so TeleOp starts with the turret in a known place. If auto runs out of time before the turret gets home, nothing breaks: TeleOp keeps the count, so the angle is still right.
- **When a turret object is created, it holds wherever it currently is.** It doesn't swing to home on its own when TeleOp starts.

---

## 4. Class Diagram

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
        +init(OpMode)
        +bindCommands()
    }

    class ShootingCommands {
        <<static factory>>
        +aimShot(Robot) Command
        +feedBalls(Robot) Command
        +shoot(Robot) Command
        +home(Robot) Command
        +autoShoot(Robot, seconds) Command
        -readyToFire(Robot) boolean
    }

    class ShooterMode {
        <<enumeration>>
        IDLE
        SPIN_UP
        HOLD_RPM
    }

    class Shooter {
        -MotorEx flywheelMotor
        -VoltageSensor battery
        -ShooterMode mode
        -double targetRPM
        +idle()
        +spinUp(rpm)
        +setRPM(rpm)
        +getMode() ShooterMode
        +getRPM() double
        +isFlywheelReady() boolean
        +idleCommand() Command
        +spinUpCommand() Command
        +periodic() Command
    }

    class TurretMode {
        <<enumeration>>
        HOLD
        HOME
        TRACK
    }

    class SearchState {
        <<enumeration>>
        GO_TO_START
        LOCKED
        LOST
        SWEEP
    }

    class Turret {
        -MotorEx turretMotor
        -PIDController pid
        -Limelight limelight
        -TurretMode mode
        -SearchState searchState
        -double targetDeg
        -double searchStartDeg
        -double lastSeenDeg
        -double lastFrameTime
        -ElapsedTime stateTimer
        -ElapsedTime loopTimer
        -double lastTime
        -int sweepDir
        +hold()
        +goHome()
        +startTracking()
        +usePreset(deg)
        +setTargetAngle(deg)
        +getMode() TurretMode
        +getAngleDeg() double
        +atTarget() boolean
        +isLocked() boolean
        +isAimed() boolean
        +wrap(deg) double
        +trackCommand() Command
        +homeCommand() Command
        +holdCommand() Command
        +presetCommand(deg) Command
        +periodic() Command
    }

    class Hood {
        -ServoEx hoodServo
        -double targetPos
        +setPosition(pos)
        +hoodToHome()
        +isAtTarget() boolean
        +homeCommand() Command
    }

    class Limelight {
        -Limelight3A limelight
        -double filteredTy
        -boolean hasTy
        -double lastFrameTime
        -ElapsedTime sinceSeen
        +pipelineSwitcher(int)
        +hasValidTarget() boolean
        +getTx() double
        +getTy() double
        +getFrameTime() double
        +getFilteredTy() double
        +periodic() Command
    }

    class Gate {
        -ServoEx gate
        -boolean isOpen
        +open()
        +close()
        +set(boolean)
        +openCommand() Command
        +closeCommand() Command
    }

    class ShotTable {
        -TreeMap table
        +lookup(ty) ShotParams
    }

    Robot *-- Shooter
    Robot *-- Turret
    Robot *-- Hood
    Robot *-- Limelight
    Robot *-- Gate
    Robot *-- ShotTable
    Robot ..> ShootingCommands : shoot(), home()
    Turret --> Limelight : reads tx and frame time
    Turret --> TurretMode
    Turret --> SearchState
    Shooter --> ShooterMode
    ShootingCommands ..> Robot : uses its parts
    ShootingCommands ..> Command : builds
```

---

## 5. State Diagrams

### 5.1 Turret modes

```mermaid
stateDiagram-v2
    [*] --> HOLD : OpMode starts (holds where it is)

    HOLD --> TRACK : trackCommand starts
    HOME --> TRACK : trackCommand starts
    TRACK --> HOLD : trackCommand ends (cancelled)
    HOLD --> HOME : homeCommand
    TRACK --> HOME : homeCommand
    HOME --> HOLD : holdCommand, setTargetAngle, or dpad preset
```

In every mode, the periodic drives the motor toward `targetDeg` and enforces the -135° to 225° limits.

### 5.2 Search states inside TRACK

```mermaid
stateDiagram-v2
    [*] --> GO_TO_START : startTracking
    GO_TO_START --> LOCKED : new frame with target
    GO_TO_START --> SWEEP : arrived, no target
    SWEEP --> LOCKED : new frame with target
    LOCKED --> LOST : target disappears
    LOST --> LOCKED : new frame with target
    LOST --> SWEEP : waited LOST_TIMEOUT_S after arriving at last-seen angle

    note right of GO_TO_START
        start angle = last-seen angle,
        or last dpad preset,
        or home
    end note
```

A dpad preset while **not** locked sends the turret back to `GO_TO_START`, aimed at the preset.

### 5.3 Flywheel modes

```mermaid
stateDiagram-v2
    [*] --> IDLE : robot starts

    IDLE --> SPIN_UP : spinUpCommand
    SPIN_UP --> HOLD_RPM : aimShot calls setRPM (once locked)
    HOLD_RPM --> HOLD_RPM : setRPM each loop (distance changes)
    SPIN_UP --> IDLE : idleCommand
    HOLD_RPM --> IDLE : idleCommand

    note right of IDLE
        FLYWHEEL_IDLE_RPM = 0 → power 0, motor floats (coasts)
        FLYWHEEL_IDLE_RPM > 0 → hold that low speed
    end note
```

### 5.4 Whole shooting sequence

```mermaid
stateDiagram-v2
    [*] --> Idle

    Idle --> Shooting : RT pressed → cancel home, schedule shoot

    state Shooting {
        [*] --> Searching : gate closed, flywheel SPIN_UP, turret TRACK
        Searching --> Aiming : turret locked → aimShot sets RPM + hood
        Aiming --> Searching : target lost (gate stays as it is)
        Aiming --> Firing : first time ready → gate opens
        Firing --> Firing : gate stays open, aimShot keeps adjusting
    }

    Shooting --> Homing : RT released → cancel shoot, schedule home
    Homing --> Shooting : RT pressed again
    Homing --> Idle : turret and hood home
```

---

## 6. Sequence Diagrams

### 6.1 Trigger pressed → lock → shooting

```mermaid
sequenceDiagram
    autonumber
    actor Op as Operator
    participant Bnd as Bindings / Button
    participant Sch as Ivy Scheduler
    participant Gate
    participant Sh as Shooter
    participant Tur as Turret
    participant LL as Limelight
    participant Aim as aimShot
    participant FB as feedBalls
    participant Hood

    Op->>Bnd: RT > 0.5 (pressed)
    Bnd->>Sch: cancel(home), schedule(shoot)
    par step 1
        Sch->>Gate: closeCommand → close()
    and
        Sch->>Sh: spinUpCommand → mode SPIN_UP
    end
    Sch->>Tur: trackCommand starts → mode TRACK, GO_TO_START

    loop every loop while the trigger is held
        Note over Tur,LL: turret periodic (TRACK)
        Tur->>LL: valid target? frame time? tx?
        alt new frame with target
            Tur->>Tur: target = angle + tx, LOCKED
        else same frame as last time
            Tur->>Tur: keep current target
        else no target
            Tur->>Tur: GO_TO_START / LOST / SWEEP rules
        end
        Note over Sh: shooter periodic powers the motor for its mode

        Sch->>Aim: execute
        opt turret.isLocked()
            Aim->>LL: getFilteredTy()
            Aim->>Sh: setRPM(table rpm) → mode HOLD_RPM
            Aim->>Hood: setPosition(table hood)
        end
    end

    Sch->>FB: wait until ready to fire
    Note over FB: turret.isAimed() and<br/>shooter.isFlywheelReady() and<br/>hood.isAtTarget()
    FB->>Gate: openCommand (gate stays open, balls feed)
```

### 6.2 Target lost and found again

```mermaid
sequenceDiagram
    autonumber
    participant Tur as Turret periodic
    participant LL as Limelight

    Note over Tur: LOCKED, following tx
    Tur->>LL: valid target?
    LL-->>Tur: no
    Tur->>Tur: LOST: keep turning to last-seen angle
    loop until arrived
        Tur->>Tur: restart stateTimer (still moving)
    end
    alt target seen again
        LL-->>Tur: new frame with target
        Tur->>Tur: LOCKED
    else waited LOST_TIMEOUT_S after arriving
        Tur->>Tur: SWEEP the full range
        LL-->>Tur: new frame with target
        Tur->>Tur: LOCKED
    end
```

### 6.3 Trigger released → home

```mermaid
sequenceDiagram
    autonumber
    actor Op as Operator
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
        Sch->>Sh: idleCommand → mode IDLE (coast)
    and
        Sch->>Hood: homeCommand (until at home)
    and
        Sch->>Tur: homeCommand → mode HOME (until at home)
    end
```

---

## 7. Build guide (pseudo code)

This section is a set of **tasks**, one per class. Each task tells you:

- **Fields**: things the class *remembers* between loops. These are declared at the top of the class.
- **Local variables**: temporary values that only exist while one method runs. Declare them inside that method.
- **Steps**: what each method needs to do, in order.
- **Check your work**: a quick way to test before moving on.

Writing the Java is up to you. Do the tasks **in order**, because later tasks use the earlier classes. Use the diagrams above to see how everything connects.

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

**Instant commands that need a requirement:** if `instant(...)` doesn't let you add `.requiring(...)`, use `Command.build()` instead:
- Put the action in **start**.
- Make **done** always return true, so it finishes right away.
- Add `.requiring(this)`.

---

### Task 1: Constants (`globals/Constants.java`)

Add these named numbers. Most need to be measured or tuned on the real robot. Put the starting value in, and add a comment saying "TUNE" until it has been checked.

**Tip: build a servo tuning OpMode first.** It's a small TeleOp where the dpad nudges a servo up or down by 0.01 and telemetry shows the position. You'll use it to find every servo number below.

#### Flywheel

| Constant | What it means | Starting value / how to find it |
|---|---|---|
| `FLYWHEEL_TICKS_PER_REV` | Encoder ticks in one turn of the **flywheel** | Look up the motor's encoder ticks per rev (28 for a bare goBILDA or REV motor at the motor shaft). If there's a gear or belt between motor and flywheel, multiply by how many times the motor turns for one flywheel turn. |
| `MIN_LAUNCH_RPM` | Speed to spin up to before we know where the target is | Use the **lowest RPM in your shot table** (Task 7), so the wheel never has to slow down once it locks on. Start at about 2000 until the table exists. |
| `FLYWHEEL_IDLE_RPM` | Speed between shots. **0 means coast** (no power). | Start at **0** to save battery. If the first shot takes too long to spin up, try about half of `MIN_LAUNCH_RPM` and check how fast the battery drains during a practice match. |
| `FLYWHEEL_RPM_TOLERANCE` | How close to the target counts as "at speed" | Start at 50. Make it smaller if shots land inconsistently. |
| `FLYWHEEL_KS` | Power needed just to overcome friction | Raise the motor power slowly from 0 in a test OpMode. The power where the wheel *just* starts turning is `KS`. |
| `FLYWHEEL_KV` | Power needed per RPM | Run the wheel at a fixed power (say 0.8) and read the RPM on telemetry. `KV` = (power − `KS`) ÷ RPM. Check it at a second power (say 0.5). It should give nearly the same answer. |
| `FLYWHEEL_KP` | How hard to correct when the speed is off | Start at 0. Once `KV` is good, raise it in small steps until the speed recovers quickly after a shot without wobbling. |
| `NOMINAL_VOLTAGE` | Battery voltage the gains were tuned at | 12.0 |

#### Turret

| Constant | What it means | Starting value / how to find it |
|---|---|---|
| `TURRET_TICKS_PER_DEG` | Encoder ticks for one degree of turret rotation | (motor ticks per rev × how many motor turns per turret turn) ÷ 360. Check it: command 90°, then measure the real angle. |
| `TURRET_MIN_DEG` | Lowest safe angle | -135 |
| `TURRET_MAX_DEG` | Highest safe angle | 225. The turret can't pass the angle between -135 and 225 (behind, on a diagonal). It was put there on purpose: it's a direction we rarely shoot from, while straight back (180) and the sides (±90) get room to adjust either way. Every direction can still be reached. The only cost is that a target just past the gap means a long swing the other way round. |
| `TURRET_HOME_DEG` | Home angle | 0. Mark the home position on the robot. The turret **must** be there when the robot turns on. |
| `TURRET_MAX_POWER` | Most power the turret may use | Already exists (0.6). Start at 0.3 while testing. |
| `TURRET_KP`, `TURRET_KD` | Turret PID gains | Already exist. Raise `KP` until the turret reaches a target quickly. Add a little `KD` if it overshoots. |
| `TURRET_AIM_TOLERANCE_DEG` | How close counts as "aimed" | Start at 1.5. Make it bigger if the turret never says it's aimed, and smaller if shots miss to the side. |
| `TURRET_SEARCH_DEG_PER_S` | Sweep speed while searching | Start at 90. Slow it down if the turret sweeps past the target without seeing it. |
| `LOST_TIMEOUT_S` | How long to wait at the last-seen angle before sweeping | 0.25. Raise it if the turret starts sweeping when the target was only blocked for a moment. |
| `TURRET_PRESET_FRONT_DEG` | Dpad up: face forward | 0 |
| `TURRET_PRESET_BACK_DEG` | Dpad down: face backward | 180 |
| `TURRET_PRESET_LEFT_DEG`, `TURRET_PRESET_RIGHT_DEG` | Dpad left / right: face each side | 90 and -90, but check which way is positive on your turret first (Task 6), and swap them if needed. |

#### Hood and gate

| Constant | What it means | Starting value / how to find it |
|---|---|---|
| `HOOD_HOME` | Hood servo position when stored | Use the servo tuning OpMode to find the stored position. |
| `HOOD_MIN`, `HOOD_MAX` | Lowest and highest safe hood positions | Use the servo tuning OpMode to find where it stops before hitting anything. Never send a value outside these. |
| `GATE_OPEN`, `GATE_CLOSED` | Gate servo positions | Use the servo tuning OpMode. |

#### Limelight

| Constant | What it means | Starting value / how to find it |
|---|---|---|
| `TY_ALPHA` | How much to smooth the `ty` reading (0 to 1; smaller is smoother but slower to react) | 0.3. Lower it if the flywheel speed jitters while locked. |

All values should be `double`. Servo positions are fractions between 0 and 1.

---

### Task 2: Gate (`subsystems/Gate.java`)

The gate already has `open()` and `close()`. You're adding a way to set it from true/false without sending the servo the same position over and over, and two set-mode commands.

**Fields:**
- the gate servo (already there)
- `isOpen`: true/false, starts as false

**Constructor:** after getting the servo, send `GATE_CLOSED` **straight to the servo**. Don't use `close()` here: `isOpen` already starts as false, so `close()` would see "already closed" and skip sending it, and the gate would start wherever it was left.

**Method `set(boolean open)`** returns nothing. Steps:
1. If `open` is the same as `isOpen`, return right away. Nothing needs to change.
2. If `open` is true, move the servo to `GATE_OPEN`. Otherwise move it to `GATE_CLOSED`.
3. Save `open` into `isOpen`.

**Change `open()` and `close()`** so they just call `set(true)` and `set(false)`.

**Method `openCommand()`** returns an instant command that calls `open()` and requires `this`.

**Method `closeCommand()`** returns an instant command that calls `close()` and requires `this`.

**Check your work:** bind one test button to `openCommand()` and another to `closeCommand()`, and watch the gate move.

---

### Task 3: Hood (`subsystems/Hood.java`, new)

Move the hood servo out of `Turret` into its own class. The hood doesn't need modes, because it just sits at whatever position it was last given.

**The servo hasn't been chosen yet, so `isAtTarget()` is a stub for now.** Write the method with a `// TODO` comment, and the rest of the robot can use it as normal. When the servo is chosen, fill it in using one of these:
- **Servo with a feedback wire** (some Axon servos have a 4th wire): read the wire on an analog port and compare the real position to `targetPos`.
- **Plain servo:** a plain servo can't report where it is, so estimate it. Remember when the hood last moved and how far, and return true once enough time has passed for a move that size.

**Fields:**
- the hood servo
- `targetPos`: the last position sent, starts at `HOOD_HOME`

**Constructor** steps:
1. Get the servo from the hardware map.
2. Send `HOOD_HOME` **straight to the servo**. Don't use `setPosition` here: `targetPos` already equals `HOOD_HOME`, so `setPosition` would see "no change" and skip sending it.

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

**Check your work:** bind test buttons to `setPosition(HOOD_MIN)`, `setPosition(HOOD_MAX)` and `homeCommand()`, and watch the hood move.

---

### Task 4: Limelight (`subsystems/Limelight.java`)

We use what the Limelight gives us directly. `tx` aims the turret. `ty` is the key into the shot lookup table, so there's no need to measure heights or work out the real distance.

The Limelight also keeps a **smoothed** `ty`. The raw reading jumps around a little every frame, and if the flywheel speed followed every jump it would never settle.

**Fields:**
- the Limelight (already there)
- `filteredTy`: the smoothed `ty`
- `hasTy`: true/false, starts as false. Whether `filteredTy` holds a real value yet.
- `lastFrameTime`: the timestamp of the last frame used for smoothing. Starts as `Double.NaN`.
- `sinceSeen`: a timer that restarts every time the target is seen

**Method `hasValidTarget()`** already exists.

**Method `getTx()`** returns a double. Steps:
1. *Local variable:* `result`, the latest result from the Limelight.
2. If `result` is null or not valid, return `Double.NaN` ("not a number", meaning "no target").
3. Otherwise return `result.getTx()`.

**Method `getTy()`**: same steps, but return `getTy()`.

**Method `getFrameTime()`** returns the latest result's **timestamp**, or `Double.NaN` if there's no result. A new number means a new camera frame. Look up the exact method name for the result's timestamp in the FTC SDK's `LLResult` documentation.

**Method `getFilteredTy()`** returns `filteredTy`.

**Method `periodic()`** returns a command with **no** requirements. Its **execute** step does this every loop:
1. If there's no valid target, or `getFrameTime()` equals `lastFrameTime` (no new frame), skip to step 6.
2. Save `getFrameTime()` into `lastFrameTime`.
3. *Local variable:* `ty` = `getTy()`.
4. If `hasTy` is false, **or** `sinceSeen` shows more than `LOST_TIMEOUT_S` seconds, start fresh: set `filteredTy` to `ty`. The old value is too stale to smooth from. Otherwise smooth: `filteredTy` = `filteredTy` + `TY_ALPHA` × (`ty` − `filteredTy`). This moves the smoothed value part of the way toward the new reading.
5. Set `hasTy` to true and restart `sinceSeen`.
6. Add `tx`, `ty` and `filteredTy` to telemetry.

**Method `pipelineSwitcher(int pipeline)`** already exists. Pipeline 0 is blue, 1 is red.

Make sure only **one** `Limelight` is ever created (in `Robot`), and that `start()` is only called in its constructor.

**Check your work:** schedule `periodic()` and watch telemetry. Move the robot left and right: `tx` should change. Drive closer and farther: `ty` and `filteredTy` should change, with `filteredTy` a little smoother. Write down whether `tx` goes **positive** when the target is to the **right**. You'll need that in Task 6.

---

### Task 5: Shooter / flywheel (`subsystems/Shooter.java`)

The flywheel has three modes. Commands set the mode, and `periodic()` powers the motor for that mode.

**Enum `ShooterMode`:** `IDLE`, `SPIN_UP`, `HOLD_RPM`.

**Fields:**
- the flywheel motor (already there)
- the battery voltage sensor
- `mode`: starts as `IDLE`
- `targetRPM`: starts at `FLYWHEEL_IDLE_RPM`

**Constructor** steps:
1. Get the flywheel motor.
2. Set the motor to plain power mode, because we do the speed control ourselves.
3. Set the motor's zero-power behavior to **float**. When power is 0, the wheel coasts instead of braking. That saves battery and keeps some speed for the next shot.
4. Get the battery voltage sensor from the hardware map.

**Method `idle()`** sets `mode` to `IDLE` and `targetRPM` to `FLYWHEEL_IDLE_RPM`.

**Method `spinUp(double rpm)`** sets `mode` to `SPIN_UP` and `targetRPM` to `rpm`. Used before we know where the target is.

**Method `setRPM(double rpm)`** sets `mode` to `HOLD_RPM` and `targetRPM` to `rpm`. Used once locked on. **The field goes on the left of the `=`.**

**Method `getMode()`** returns `mode`.

**Method `getRPM()`** returns a double. Steps:
1. *Local variable:* `ticksPerSecond`, read from the motor's velocity.
2. Return `ticksPerSecond` × 60 ÷ `FLYWHEEL_TICKS_PER_REV`.

**Method `isFlywheelReady()`** returns true only if **all** of these are true:
- `mode` is **not** `IDLE`
- `targetRPM` is greater than 0
- the difference between `getRPM()` and `targetRPM` (always positive) is no more than `FLYWHEEL_RPM_TOLERANCE`

**Method `idleCommand()`** returns an instant command that calls `idle()` and requires `this`.

**Method `spinUpCommand()`** returns an instant command that calls `spinUp(MIN_LAUNCH_RPM)` and requires `this`.

**Method `periodic()`** returns a command with **no** requirements, so nothing ever interrupts it. Its **execute** step does this every loop:
1. *Local variable:* `power`, starts at 0.
2. If `targetRPM` is more than 0:
   1. *Local variable:* `feedforward` = `FLYWHEEL_KS` + `FLYWHEEL_KV` × `targetRPM`.
   2. *Local variable:* `feedback`. In `SPIN_UP` mode it's 0, so feedforward alone gets the wheel moving fast. In `IDLE` or `HOLD_RPM` mode, it's `FLYWHEEL_KP` × (`targetRPM` − `getRPM()`).
   3. `power` = (`feedforward` + `feedback`) × `NOMINAL_VOLTAGE` ÷ battery voltage. This gives the same speed on a fresh or tired battery.
3. Keep `power` between 0 and 1. **Never negative**, so the motor never brakes the wheel. If it's going faster than the target, it just coasts down.
4. Set the motor power to `power`.
5. Add `mode`, `getRPM()` and `targetRPM` to telemetry.

If `FLYWHEEL_IDLE_RPM` is 0, idle mode gives power 0, and the float setting makes the wheel coast.

**Check your work:** schedule `periodic()`, and bind test buttons to `setRPM(3000)` and `idle()`. The RPM should climb to about 3000 and hold. On idle, it should coast down slowly, not stop sharply.

---

### Task 6: Turret (`subsystems/Turret.java`)

The turret has three modes. Commands set the mode, and `periodic()` decides the target angle for that mode, then drives the motor there. The turret is **given** the Limelight in its constructor; it doesn't create its own. Read section 2.5 first.

**Enums:**
- `TurretMode`: `HOLD`, `HOME`, `TRACK`
- `SearchState`: `GO_TO_START`, `LOCKED`, `LOST`, `SWEEP`

**Fields:**
- the turret motor (already there)
- the PID controller (already there)
- `limelight`: passed into the constructor
- `mode`: starts as `HOLD`
- `searchState`: starts as `GO_TO_START`
- `targetDeg`: set in the constructor
- `searchStartDeg`: where to start looking. Starts at `TURRET_HOME_DEG`. The dpad presets change it.
- `lastSeenDeg`: the turret angle where the target was last seen. Starts as `Double.NaN` ("unknown").
- `lastFrameTime`: the timestamp of the last camera frame used. Starts as `Double.NaN`.
- `stateTimer`: a timer, used for the `LOST` wait
- `loopTimer` and `lastTime`: used to work out how long each loop took
- `sweepDir`: +1 or −1, the direction of the sweep. Starts at +1.

Remove the hood servo from this class, and stop creating a `Limelight` here.

**Static field:**
- `encoderZeroed`: true/false, starts as false. It's static, so it keeps its value between OpModes until the robot app restarts (see section 3.5).

**Constructor** (takes the hardware map **and** the `Limelight`). Steps:
1. Save the Limelight into the field.
2. Get the motor and set it to brake at zero power.
3. Decide whether to zero the encoder:
   - In **auto** (`OP_MODE_TYPE` is `AUTO`): always reset the encoder to 0. The turret is placed at home for the match.
   - In **TeleOp**: only reset it if `encoderZeroed` is false. That means no OpMode has zeroed it since the robot app started, so the turret must be at home now.
   - After resetting, set `encoderZeroed` to true.
4. Set `targetDeg` to the current angle, so the turret holds where it is instead of swinging to home when the OpMode starts.

**Check before relying on this:** make sure nothing else resets the encoder when the motor object is created or its run mode is set. The SolversLib motor class might. Test it: run auto, leave the turret turned to about 90°, then start TeleOp. Telemetry should still show about 90°.

**Method `getAngleDeg()`** returns the encoder position ÷ `TURRET_TICKS_PER_DEG`.

**Method `wrap(double deg)`** returns a double. It makes any angle fit inside the safe range. The range -135 to 225 is exactly 360°, so every direction has one legal angle. Steps:
1. While `deg` is less than `TURRET_MIN_DEG`, add 360.
2. While `deg` is greater than or equal to `TURRET_MAX_DEG`, subtract 360.
3. Return `deg`.

*Example:* 250 becomes -110 (same direction, inside the limits). -200 becomes 160.

**Mode-setting methods:**
- **`hold()`**: set `mode` to `HOLD` and `targetDeg` to the current angle. The turret stays where it is.
- **`goHome()`**: set `mode` to `HOME`.
- **`setTargetAngle(double deg)`**: set `mode` to `HOLD` and `targetDeg` to `wrap(deg)`. Useful for testing and auto.
- **`startTracking()`**: steps:
  1. Set `mode` to `TRACK` and `searchState` to `GO_TO_START`.
  2. Restart `loopTimer` and set `lastTime` to 0.
  3. If `lastSeenDeg` is known (not `NaN`), set `targetDeg` to `lastSeenDeg`. Otherwise set it to `searchStartDeg`.
- **`usePreset(double deg)`**: called by the dpad. Steps:
  1. Set `searchStartDeg` to `wrap(deg)`.
  2. Forget the last-seen angle: set `lastSeenDeg` to `NaN`. The operator knows better.
  3. If `mode` is `TRACK`: if `searchState` is **not** `LOCKED`, set `targetDeg` to `searchStartDeg` and `searchState` to `GO_TO_START`. If it **is** locked, do nothing else; it's already on target.
  4. Otherwise (`HOLD` or `HOME`): set `mode` to `HOLD` and `targetDeg` to `searchStartDeg`, so the turret turns there now, ready for the next shot.

**Question methods:**
- **`getMode()`** returns `mode`.
- **`atTarget()`** returns true if the difference between `getAngleDeg()` and `targetDeg` (always positive) is less than `TURRET_AIM_TOLERANCE_DEG`.
- **`isLocked()`** returns true if `mode` is `TRACK` **and** `searchState` is `LOCKED`.
- **`isAimed()`** returns true if `isLocked()` **and** `atTarget()`. This is the turret's "ready to shoot" answer.

**Commands:**
- **`trackCommand()`** is a **while-running** command built with `Command.build()`:
  - **start:** call `startTracking()`.
  - **done:** leave it out, so it runs until cancelled.
  - **end:** call `hold()`. **This is required.** Without it, the turret keeps tracking after the trigger is released.
  - **requiring:** `this`.
- **`homeCommand()`** is a **set-mode** command that waits until the turret arrives:
  - **start:** call `goHome()`.
  - **done:** return `atTarget()`.
  - No **end** step: the mode stays `HOME`, which keeps holding at home.
  - **requiring:** `this`.
- **`holdCommand()`** returns an instant command that calls `hold()` and requires `this`.
- **`presetCommand(double deg)`** returns an instant command that calls `usePreset(deg)`. It has **no** requirement (see section 2.2).

**Method `periodic()`** returns a command with **no** requirements. Its **execute** step does this every loop:

1. **Decide the target angle for the current mode:**
   - **`HOLD`:** do nothing. Keep the `targetDeg` that's already set.
   - **`HOME`:** set `targetDeg` to `TURRET_HOME_DEG`.
   - **`TRACK`:** do the tracking steps below.
2. **Drive the motor toward `targetDeg`** (the same for every mode):
   1. *Local variable:* `angle` = `getAngleDeg()`.
   2. *Local variable:* `power` = the PID controller's output for going from `angle` to `targetDeg`.
   3. Keep `power` between −`TURRET_MAX_POWER` and +`TURRET_MAX_POWER`.
   4. **Safety:** if `angle` is at or below `TURRET_MIN_DEG` and `power` is negative, set `power` to 0. If `angle` is at or above `TURRET_MAX_DEG` and `power` is positive, set `power` to 0.
   5. Set the motor power.
3. Add `mode`, `searchState`, `angle` and `targetDeg` to telemetry.

**Tracking steps** (only in `TRACK` mode):
1. *Local variables:* `now` = `loopTimer` seconds, and `dt` = `now` − `lastTime` (the seconds since the last loop). Then save `now` into `lastTime`.
2. *Local variables:* `seesTarget` = the Limelight's `hasValidTarget()`, and `frameTime` = the Limelight's `getFrameTime()`.
3. **If `seesTarget` and `frameTime` is different from `lastFrameTime`** (a new frame with the target):
   1. Save `frameTime` into `lastFrameTime`.
   2. Set `targetDeg` to `wrap(current angle + tx)`. The camera turns with the turret, so `tx` says how much further to go. *(If Task 4 showed `tx` is negative when the target is right, use **minus** here.)*
   3. Save `targetDeg` into `lastSeenDeg`.
   4. Set `searchState` to `LOCKED`, and stop here.
4. **If `seesTarget` but it's the same frame as last time:** do nothing, and stop here. Keep the current target until a new frame arrives.
5. **Otherwise there's no target. What to do depends on `searchState`:**
   - **`LOCKED`:** the target just disappeared. Set `searchState` to `LOST` and restart `stateTimer`. Keep `targetDeg` as it is, so the turret finishes turning to where it last saw the target.
   - **`LOST`:** if the turret is **not** `atTarget()` yet, restart `stateTimer`, because it's still on its way. If it **is** at the target and `stateTimer` shows more than `LOST_TIMEOUT_S`, set `searchState` to `SWEEP`.
   - **`GO_TO_START`:** if the turret is `atTarget()`, set `searchState` to `SWEEP`.
   - **`SWEEP`:**
     1. *Local variable:* `next` = `targetDeg` + `sweepDir` × `TURRET_SEARCH_DEG_PER_S` × `dt`. Step from the **target**, not the measured angle. Stepping from the measured angle gives the PID an error so tiny that the turret barely moves.
     2. If `next` is within 5° of `TURRET_MAX_DEG`, set `sweepDir` to −1. If it's within 5° of `TURRET_MIN_DEG`, set it to +1.
     3. Set `targetDeg` to `next`.

**Check your work, in this order:**
1. With `TURRET_MAX_POWER` low, bind test buttons to `setTargetAngle(0)`, `(90)`, `(-90)` and `(180)`. Make sure it reaches each angle and **never** passes the limits. Write down which way is positive. You'll need that for the dpad presets.
2. Bind a button so that pressing it schedules `trackCommand()` and releasing it cancels the same command. While it's held, the turret should turn to its start angle, sweep if it doesn't see the target, then stop on the target and follow it as you move the robot. When you let go, telemetry should show `HOLD` and the turret should stop where it is.
3. While tracking, cover the camera for a moment. The turret should hold its aim (`LOST`) and pick the target back up when you uncover it. Cover it longer and it should start sweeping.
4. Bind a button to `homeCommand()`. The turret should return to 0.

---

### Task 7: ShotTable (`subsystems/ShotTable.java`, new)

Turns the Limelight's smoothed `ty` into a flywheel speed and a hood position.

**Helper class `ShotParams`** (can live inside `ShotTable`) has two fields, `rpm` and `hood`, and a constructor that sets both.

**Fields:**
- `table`: a `TreeMap` from `ty` (Double) to `ShotParams`. A `TreeMap` keeps its keys sorted, which the lookup needs.

**How to fill the table (on the field):**
1. Put the robot at a shooting spot and write down `filteredTy` from telemetry.
2. Adjust RPM and hood (using test buttons) until shots score reliably. Write down `ty`, RPM and hood.
3. Repeat at 5 to 7 spots, from closest to farthest.
4. In the constructor, `put` each row into `table`.

It doesn't matter whether `ty` goes up or down as you move away. The `TreeMap` sorts it either way. Once the table is done, set `MIN_LAUNCH_RPM` to the lowest RPM in it.

**Method `lookup(double ty)`** returns a `ShotParams`. Steps:
1. *Local variable:* `clampedTy`, which is `ty` kept between the table's first key and last key. Off the edge of the table, use the closest row.
2. *Local variables:* `low`, the entry with the biggest key **at or below** `clampedTy` (`floorEntry`), and `high`, the entry with the smallest key **at or above** it (`ceilingEntry`).
3. If `low` and `high` have the same key, return `low`'s value.
4. *Local variable:* `fraction` = (`clampedTy` − low key) ÷ (high key − low key). It's 0 at `low`, 1 at `high`, and in between otherwise.
5. Return a new `ShotParams` where:
   - rpm = low rpm + `fraction` × (high rpm − low rpm)
   - hood = low hood + `fraction` × (high hood − low hood)

*Example:* the table has `ty` 10 → 2800 RPM and `ty` 6 → 3200 RPM. At `ty` 8 you're halfway, so the RPM is 3000.

**Check your work:** in a test OpMode, print `lookup` for a `ty` that's exactly in the table, one halfway between two rows, and one off each end.

---

### Task 8: ShootingCommands (`commands/ShootingCommands.java`, new)

This is a **factory class**: a class of static methods that **make** commands. It has no fields and is never created with `new`. Each method takes the `Robot`, so it can reach every part, and returns a new `Command`.

Only commands that combine **several** subsystems go here. The single-subsystem commands were built in Tasks 2–6; this class just uses them.

#### Building blocks

**Private method `readyToFire(robot)`** returns true only if **all three** are true:
- the turret is aimed (`turret.isAimed()`)
- the flywheel is ready (`shooter.isFlywheelReady()`)
- the hood is at its target (`hood.isAtTarget()`)

**`aimShot(robot)`** returns a command that runs every loop until cancelled. *(Steps 4–5)* Every loop:
1. If the turret is **not** locked, do nothing this loop. The flywheel and hood keep their last settings.
2. *Local variable:* `shot` = shot table `lookup` of the Limelight's `getFilteredTy()`.
3. Call the shooter's `setRPM` with the bigger of `shot.rpm` and `MIN_LAUNCH_RPM`.
4. Call the hood's `setPosition(shot.hood)`.

It requires the shooter and the hood.

**`feedBalls(robot)`** returns a `sequential` of: *(Steps 6–8)*
1. `waitUntil` `readyToFire` is true. *(Step 6)*
2. `gate.openCommand()`. *(Step 7)*

The gate then **stays open** until `home` closes it, so the balls feed one after another. *(Step 8)*

#### Putting them together

**`shoot(robot)`** returns this tree (see section 3.1):

- `sequential` of:
  1. `parallel` of `gate.closeCommand()` and `shooter.spinUpCommand()` *(Step 1)*
  2. `parallel` of: *(Steps 2–8)*
     - `turret.trackCommand()`
     - `aimShot(robot)`
     - `feedBalls(robot)`

**`home(robot)`** returns this tree (see section 3.2): *(Step 9)*

- `sequential` of:
  1. `gate.closeCommand()`
  2. `parallel` of `shooter.idleCommand()`, `hood.homeCommand()` and `turret.homeCommand()`

Every command in `home` is a **set-mode** command, so `home` puts each part in a known state by itself. It doesn't depend on any `end` step having run.

**`autoShoot(robot, double seconds)`** returns this tree (see section 3.3):

- `sequential` of:
  1. `race` of `shoot(robot)` and `waitMs` for `seconds` × 1000 milliseconds
  2. `home(robot)`

**Check your work:**
1. With the turret tracking (from the Task 6 test), schedule `aimShot` too. The RPM and hood should change as you drive closer and farther.
2. Test `home` on its own.
3. Test the full `shoot` (Task 9).
4. In a test auto, schedule `autoShoot(robot, 3)`. It should shoot for about 3 seconds and then put everything home.

---

### Task 9: Wiring it together

`Robot` only creates the parts and binds the buttons. No command logic goes here.

**`controls/Bindings.java`**
- Add `getOperatorRightTriggerButton()`. It returns a `Button` that counts as pressed when the operator's right trigger is more than 0.5. Copy the pattern of the other button methods.
- Add buttons for the operator's four dpad directions, such as `getOperatorDpadUp()`, following the same pattern.

**`globals/Robot.java`**
- **Fields:** add public fields for the shooter, turret, hood, Limelight, gate and shot table.
- **In `init`**, steps:
  1. Create the Limelight **once**.
  2. Create the turret, passing it the Limelight.
  3. Create the shooter, hood, gate and shot table.
  4. Switch the Limelight pipeline: red pipeline if `ALLIANCE_COLOR` is red, otherwise blue.
  5. Schedule the `periodic()` commands for the shooter, turret and Limelight, next to `drive.periodic()`. Do this for **both** TeleOp and auto.
- **In `bindCommands`** (TeleOp only):
  1. *Local variables:* `shoot` = `ShootingCommands.shoot(this)` and `home` = `ShootingCommands.home(this)`. Make each **once**, so the button cancels the same command it scheduled.
  2. Get the operator right trigger button once.
  3. **When pressed** (use the version that takes plain code, not a command): cancel `home`, then schedule `shoot`.
  4. **When released**: cancel `shoot`, then schedule `home`.
  5. Bind each operator dpad direction, **when pressed**, to `turret.presetCommand(...)` with the matching preset angle: up = front, down = back, left and right = the sides.

**`Opmode/IvyManualOpMode.java`** and **`Opmode/IvyAutoOpMode.java`**
- Inside the main loop, every time through:
  1. Call `Bindings.update()` (TeleOp). Without it, the trigger and dpad are never noticed.
  2. Call `Scheduler.execute()`.
  3. Call `telemetry.update()`. Without it, nothing added to telemetry ever appears on the Driver Hub, and every "check telemetry" test in this guide shows nothing.

**Auto routines** schedule commands from `ShootingCommands` directly, with no buttons. For example, a sequence of: drive to a spot, `autoShoot(robot, 3)`, drive away. Every auto should end with the turret home (section 3.5).

**Clean-up:** once this works, delete the empty `AutoShootCommand.java` and `ManualShoot.java`, along with the other legacy command classes.

**Check your work:**
1. Hold the trigger with the target in view. The turret should find it, the flywheel should speed up, the hood should move, and then the gate should open and stay open.
2. Let go. The gate closes, the flywheel coasts (or drops to idle), and the turret and hood go home. Telemetry should show the turret mode as `HOME`, not `TRACK`.
3. Press again quickly while it's homing. It should go straight back to shooting.
4. Press and release several times in a row. It should behave the same every time. This checks that re-scheduling the same `shoot` and `home` objects works.
5. With the trigger released, press each dpad direction. The turret should turn to that preset. Then hold the trigger: it should start looking from there.
6. While shooting and **not** locked, press a dpad direction. The turret should jump to that preset and look there. While locked, the dpad should do nothing.
7. Run auto, then start TeleOp **without** turning the robot off. Telemetry should show the turret's real angle, not 0, if it isn't at home.

---

## 8. Tuning order

- [ ] Find the servo numbers (`GATE_*`, `HOOD_*`) with the servo tuning OpMode, and check `TURRET_TICKS_PER_DEG`.
- [ ] Turret: test the angle targets and the limits (Task 6 check, step 1) before letting it track. Set the left/right preset signs to match.
- [ ] Limelight: confirm the sign of `tx`, and check that `ty` changes smoothly as you drive closer and farther.
- [ ] Flywheel: find `KS`, then `KV` (open-loop RPM within about 5%), then `KP`.
- [ ] Shot table: at 5–7 spots on the field, record `ty` and tune RPM and hood until shots score. Then set `MIN_LAUNCH_RPM` to the lowest RPM in the table.
- [ ] Set `FLYWHEEL_RPM_TOLERANCE` tight enough for consistent shots.
- [ ] Try `FLYWHEEL_IDLE_RPM` at 0 first. Only raise it if spin-up is too slow, and check the battery after a full practice match.
- [ ] Once the hood servo is chosen, replace the `isAtTarget()` stub.

---

## 9. Later improvements

These aren't needed to get shooting working. Try them if testing shows a need.

- **Close the gate between shots.** If the flywheel loses too much speed when balls feed back to back, change `feedBalls` into a **loop** of a sequential of four steps: wait until ready, open the gate, wait until **not** ready, close the gate. Each ball then waits for the flywheel to recover. A related option is closing the gate whenever the turret loses its lock, so no ball fires while it's searching.
- **Bulk reads.** Each encoder read is a separate trip to the hub. The hub can read everything at once each loop ("bulk caching"), which makes loops faster and tracking smoother. Test with Pedro's driving afterwards, to check nothing changes.
- **Camera delay correction.** Each frame is a little old by the time the code sees it, and the turret may have moved since. Remembering the turret's angle when the frame was taken, rather than using the current angle, aims more precisely while the turret is moving.
- **Smarter search start.** Use Pedro's robot position to work out roughly where the goal is, and start the search there instead of at a preset.
- **Shooting while moving.** Lead the shot to account for the robot's own speed.
