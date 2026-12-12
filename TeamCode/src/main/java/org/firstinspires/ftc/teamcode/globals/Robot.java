package org.firstinspires.ftc.teamcode.globals;


import static com.pedropathing.ivy.Scheduler.schedule;

import com.pedropathing.follower.Follower;
import com.pedropathing.ivy.Command;
import com.pedropathing.ivy.Scheduler;
import com.qualcomm.hardware.sparkfun.SparkFunOTOS;
import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.IMU;

import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.teamcode.commands.ShootingCommandsFactory;
import org.firstinspires.ftc.teamcode.globals.controls.Bindings;
import org.firstinspires.ftc.teamcode.globals.controls.Button;
import org.firstinspires.ftc.teamcode.globals.shooting.ShotTable;
import org.firstinspires.ftc.teamcode.subsystems.Drive;
import org.firstinspires.ftc.teamcode.subsystems.Gate;
import org.firstinspires.ftc.teamcode.subsystems.Hood;
import org.firstinspires.ftc.teamcode.subsystems.Intake;
import org.firstinspires.ftc.teamcode.subsystems.Limelight;
import org.firstinspires.ftc.teamcode.subsystems.Shooter;
import org.firstinspires.ftc.teamcode.subsystems.Turret;


public class Robot {

    // Components
    public IMU imu;

    private static final Robot instance = new Robot();
    public Telemetry telemetry;

    // Subsystems
    public Drive drive;
    public SparkFunOTOS otos;
    public Intake intake;
    public Hood hood;
    public Gate gate;
    public Shooter shooter;
    public Turret turret;
    public Limelight limelight;
    public ShotTable shotTable;



    public static Robot getInstance() {
        return instance;
    }

    public void init(OpMode opMode) {
        this.telemetry = opMode.telemetry;
        HardwareMap hwMap = opMode.hardwareMap;
        Bindings.init(opMode.gamepad1, opMode.gamepad2);
//        imu = hwMap.get(IMU.class, "imu");
//        imu.initialize(new IMU.Parameters(new RevHubOrientationOnRobot(RevHubOrientationOnRobot.LogoFacingDirection.UP, RevHubOrientationOnRobot.UsbFacingDirection.FORWARD)));
//        this.otos = (SparkFunOTOS) hwMap.get("Spark");
        Follower follower = org.firstinspires.ftc.teamcode.pedroPathing.Constants.create(hwMap);
        this.drive = new Drive(hwMap, follower);

        this.intake = new Intake(hwMap);

        this.limelight = new Limelight(hwMap);
        this.gate = new Gate(hwMap);
        this.shooter = new Shooter(hwMap);
        this.turret = new Turret(hwMap, limelight);
        this.hood = new Hood(hwMap);
        // From assets/shot_table.json. Missing, empty or broken file = one shooting position.
        this.shotTable = ShotTable.fromAsset(hwMap);

        // One status line in the Driver Station log. The log stays on screen, so it's only added once.
        boolean red = Constants.ALLIANCE_COLOR == Constants.AllianceColor.RED;
        telemetry.log().add("%s alliance (pipeline %d) · shot table: %s",
                red ? "Red" : "Blue",
                red ? Constants.RED_PIPELINE : Constants.BLUE_PIPELINE,
                shotTable.isSingleShot() ? "SINGLE SHOT" : shotTable.size() + " rows");

        if (Constants.OP_MODE_TYPE == Constants.OpModeType.TELEOP) {
            bindCommands();
        }

        Scheduler.schedule(drive.periodic(), limelight.periodic(), gate.periodic(), shooter.periodic(), turret.periodic(), hood.periodic(), intake.periodic());
    }


    /** TeleOp controls. Everything is on the driver's gamepad (gamepad 1) for now. */
    public void bindCommands() {
        // Sticks: drive. Right trigger: speed boost.
        schedule(Robot.getInstance().drive.driveRobotCentric());

        // Bumpers: intake in / spit out.
        Bindings.getDriverRightBumper().toggleWhenPressed(intake.doRunIntake(), intake.doStop());
        Bindings.getDriverLeftBumper().toggleWhenPressed(intake.doVomit(), intake.doStop());

        // Left trigger: hold to shoot, let go to put everything home.
        // Each command is made ONCE, so the trigger always cancels the same one it scheduled.
        Command shoot = ShootingCommandsFactory.shootCommand();
        Command home = ShootingCommandsFactory.homeCommand();
        Button shootTrigger = Bindings.getDriverLeftTriggerButton();
        shootTrigger.whenPressed(() -> {
            home.cancel();
            Scheduler.schedule(shoot);
        });
        shootTrigger.whenReleased(() -> {
            shoot.cancel();
            Scheduler.schedule(home);
        });

        // Dpad: turret presets (there's no front preset; straight ahead is out of reach).
//        Bindings.getDriverDpadDown().whenPressed(turret.presetCommand(Constants.TURRET_PRESET_BACK_DEG));
//        Bindings.getDriverDpadLeft().whenPressed(turret.presetCommand(Constants.TURRET_PRESET_LEFT_DEG));
//        Bindings.getDriverDpadRight().whenPressed(turret.presetCommand(Constants.TURRET_PRESET_RIGHT_DEG));
    }


}