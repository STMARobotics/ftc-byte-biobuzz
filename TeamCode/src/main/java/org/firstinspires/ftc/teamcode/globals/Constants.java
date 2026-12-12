package org.firstinspires.ftc.teamcode.globals;

public class Constants {
    public enum OpModeType {
        AUTO,
        TELEOP
    }
    public enum AllianceColor {
        RED,
        BLUE
    }

    public static OpModeType OP_MODE_TYPE;
    public static AllianceColor ALLIANCE_COLOR = AllianceColor.BLUE;
    public static final double MINIMUM_SPEED = 0.65;

    // Hardware Names
    public static final String FRONT_RIGHT_MOTOR = "FrontRightMotor";
    public static final String FRONT_LEFT_MOTOR = "FrontLeftMotor";
    public static final String BACK_LEFT_MOTOR = "BackLeftMotor";
    public static final String BACK_RIGHT_MOTOR = "BackRightMotor";
    public static final String FLYWHEEL_MOTOR ="FlywheelMotor";
    public static final String FLYWHEEL_MOTOR2 ="FlywheelMotor2";
    public static final String INTAKE_MOTOR ="IntakeMotor";
    public static final String GATE_SERVO = "Gate";
    public static final String KICKER_SERVO  = "Kicker";
    public static final String TURRET_MOTOR = "Turret";
    public static final String HOOD_SERVO = "Hood";
    public static final String LIMELIGHT = "Limelight";





    //    limelight constants
    public static final int LIMELIGHT_POLL_HZ = 90; // check num
    public static final int BLUE_PIPELINE = 0;
    public static final int RED_PIPELINE = 1;
//  How much to smooth the ty reading (0 to 1; smaller is smoother but slower to react)
//  0.3. Lower it if the flywheel speed jitters while locked.
// TUNE
    public static final double TY_ALPHA = .3;
    // used to help determine which tag to use when it sees two
    // TUNE
    public static final double TAG_SWITCH_AREA_RATIO = 1.5;

//   kicker constants
// TUNE
    public static final double KICKER_ON_FLOOR = 0; //DO NOT RUN THIS THE NUMBER IS COMPLETLY MADE UP
    // TUNE
    public static final double KICKER_STORED = 0; //DO NOT RUN THIS THE NUMBER IS COMPLETLY MADE UP

// Flywheel Constants
// TODO: 11/30/26 need to find the actual ticks
// TUNE
    public static final int FLYWHEEL_TICKS_PER_REV = 28;
    // TODO: 11/30/26 need to set this to a value based on the lookup table when we get it set
    // TUNE
    public static final int MIN_LAUNCH_RPM = 4000;
    // Set to 0 so it just coasts when idle vs maintaining a min this will be tuned based on battery usage
    public static final int FLYWHEEL_IDLE_RPM = 0;
    // TODO: 11/30/26 This will need to be tuned to make sure it is close enough to use, but not so tight that it is never at the value
    // TUNE
    public static final int FLYWHEEL_RPM_TOLERANCE = 50;
//    Power needed just to overcome friction
//    Raise the motor power slowly from 0 in a test OpMode. The power where the wheel just starts turning is KS
// TUNE
    public static final double FLYWHEEL_KS = .1;

//    Power needed per RPM
//    Run the wheel at a fixed power (say 0.8) and read the RPM on telemetry. KV = (power − KS) ÷ RPM. Check it at a second power (say 0.5). It should give nearly the same answer.
// TUNE
    public static final double FLYWHEEL_KV = .8;
//    How hard to correct when the speed is off
//    Start at 0. Once KV is good, raise it in small steps until the speed recovers quickly after a shot without wobbling.
// TUNE
    public static final double FLYWHEEL_KP = 0.0;
//    Battery voltage the gains were tuned at
// TUNE
    public static final double FLYWHEEL_NOMINAL_VOLTAGE = 12.0;

// Shot table
//    The rows are in TeamCode/src/main/assets/shot_table.json (pasted from the Shot Table Tuner).
//    If that file is missing, empty or broken, every ty uses this one shot instead.
// TUNE
    public static final double SINGLE_SHOT_RPM = 2000;
// TUNE
    public static final double SINGLE_SHOT_HOOD = 0.0;

// Turret
// TODO: 11/30/26 This needs to be tuned motor ticks per rev times how many motor turns per turret turn then divide this by 360
// TUNE
    // A double, not an int: ticks ÷ an int would drop the decimals and the angle would jump.
    public static final double TURRET_TICKS_PER_DEG = 100;
    // 0° = home = the turret facing the BACK of the robot. The hard stops are just past ±150°,
    // so the turret can't reach the 60° straight ahead of the robot (from 150° round to -150°).
    public static final double TURRET_MIN_DEG = -150;
    public static final double TURRET_MAX_DEG = 150;
    // TUNE
    public static final double TURRET_MAX_POWER = .3;
    // TUNE
    // Starting value: 10° off gives 0.1 power. Tune it with Turret Calibration (T11).
    public static final double TURRET_KP = 0.01;
    // TUNE
    public static final double TURRET_KD = 0.000;// made up num
    // Integral gain. Usually stays 0.
    public static final double TURRET_KI = 0.00;
    // TUNE
    public static final double TURRET_AIM_TOLERANCE_DEG = 1.5;
    // TUNE
    public static final double LOST_TIMEOUT_S = .25;
    // No front preset: straight ahead is out of the turret's reach.
    public static final double TURRET_PRESET_BACK_DEG = 0;
    public static final double TURRET_PRESET_LEFT_DEG = -90;
    public static final double TURRET_PRESET_RIGHT_DEG = 90;
    public static final double TURRET_MANUAL_DEG_PER_S = 60;
    public static final int TURRET_HOME =  0;//made up num

// hood
    public static final double HOOD_HOME = 0;//made up num,
    public static final double HOOD_MIN = 0;
    // TODO: 11/30/26 Need to determine what this is for the hood
    // TUNE
    public static final double HOOD_MAX = 0;

    public static final double HOOD_TOLERANCE = .02;

// GATE
// TODO: 11/30/26 Need to determine what this value is
    // TUNE
    public static final double GATE_OPEN = 0.35;
    public static final double GATE_CLOSED = 0.5;
    // How long the shot table tuner opens the gate to let ONE ball through.
    // Long enough for one ball, short enough that a second one doesn't follow.
    // TUNE
    public static final long GATE_SINGLE_SHOT_MS = 300;


// Auto (shoot, then park: left, forward, left). All distances and times are made up. TUNE
//    The turret turns here first, so the goal is in the camera's view (0 = facing the back).
// TUNE
    public static final double AUTO_TURRET_START_DEG = 0;
//    How long to shoot before parking.
// TUNE
    public static final double AUTO_SHOOT_SECONDS = 5;
//    true: park with Pedro Pathing and the OTOS (distances in inches).
//    false: park on timers (seconds at AUTO_TIMED_POWER), like the old drive-forward auto.
    public static final boolean AUTO_USE_PEDRO = true;
// TUNE
    public static final double AUTO_LEFT_1_IN = 12;
// TUNE
    public static final double AUTO_FORWARD_IN = 24;
// TUNE
    public static final double AUTO_LEFT_2_IN = 12;
// TUNE
    public static final double AUTO_TIMED_POWER = 0.5;
// TUNE
    public static final double AUTO_LEFT_1_S = 0.5;
// TUNE
    public static final double AUTO_FORWARD_S = 1.0;
// TUNE
    public static final double AUTO_LEFT_2_S = 0.5;

    // Intake
    public static final double INTAKE_SPEED = -0.75;

    public static final double INTAKE_STOP = 0;

}