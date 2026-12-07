package org.firstinspires.ftc.teamcode.globals;


import static com.pedropathing.ivy.Scheduler.schedule;

import com.pedropathing.follower.Follower;
import com.pedropathing.ivy.Scheduler;
import com.qualcomm.hardware.sparkfun.SparkFunOTOS;
import com.qualcomm.robotcore.eventloop.opmode.OpMode;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.IMU;

import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.teamcode.controls.Bindings;
import org.firstinspires.ftc.teamcode.shooting.ShotTable;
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

        if (Constants.OP_MODE_TYPE == Constants.OpModeType.TELEOP) {
            bindCommands();
        }

        Scheduler.schedule(drive.periodic(), limelight.periodic(), gate.periodic(), shooter.periodic(), turret.periodic(), hood.periodic(), intake.periodic());
    }


    public void bindCommands() {
        schedule(Robot.getInstance().drive.driveRobotCentric());
        Bindings.getDriverRightBumper().toggleWhenPressed(intake.doRunIntake(), intake.doStop());
        Bindings.getDriverLeftBumper().toggleWhenPressed(intake.doVomit(), intake.doStop());
    }


}