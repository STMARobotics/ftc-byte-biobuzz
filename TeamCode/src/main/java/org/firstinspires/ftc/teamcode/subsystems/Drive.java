package org.firstinspires.ftc.teamcode.subsystems;

import static org.firstinspires.ftc.teamcode.globals.Constants.*;

import com.pedropathing.follower.Follower;
import com.pedropathing.ivy.Command;
import com.pedropathing.ivy.pedro.PedroCommands;
import com.pedropathing.math.Pose;
import com.pedropathing.paths.Path;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.util.ElapsedTime;

import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.teamcode.globals.controls.Bindings;
import org.firstinspires.ftc.teamcode.globals.Robot;

public class Drive  {

    private final Robot robot = Robot.getInstance();
    private final Follower follower;

    public double getForward() {
        return forward;
    }
    public double getStrafe() {
        return strafe;
    }

    public double getTurn() {
        return turn;
    }

    private double forward;
    private double strafe;
    private double turn;

    private DcMotorEx frontRightMotor;
    private DcMotorEx frontLeftMotor;
    private DcMotorEx backLeftMotor;
    private DcMotorEx backRightMotor;

    public Drive(HardwareMap hwMap, Follower follower){
        this.follower = follower;
        this.frontRightMotor = hwMap.get(DcMotorEx.class, FRONT_RIGHT_MOTOR);
        this.frontLeftMotor = hwMap.get(DcMotorEx.class, FRONT_LEFT_MOTOR);
        this.backLeftMotor = hwMap.get(DcMotorEx.class, BACK_LEFT_MOTOR);
        this.backRightMotor = hwMap.get(DcMotorEx.class, BACK_RIGHT_MOTOR);
    }

    public void driveRobotCentric(double forward, double strafe, double turn) {
        this.forward = forward;
        this.strafe = strafe;
        this.turn = turn;

        follower.manual(forward, strafe, turn);
        follower.update();
    }
    /** Adds the drive's values to telemetry. Called every loop by periodic(). */
    public void addTelemetry(Telemetry telemetry) {
        // Line 1: what the drive was asked to do (forward, strafe, turn), plus the heading.
        telemetry.addData("Drive in", "F %.2f  S %.2f  T %.2f  H %.2f",
                this.getForward(), this.getStrafe(), this.getTurn(), this.follower.pose().heading());
        // Line 2: the power each motor got (front left, front right, back left, back right).
        telemetry.addData("Drive pwr", "FL %.2f  FR %.2f  BL %.2f  BR %.2f",
                this.frontLeftMotor.getPower(), this.frontRightMotor.getPower(),
                this.backLeftMotor.getPower(), this.backRightMotor.getPower());
    }

    public void stop() {
        this.driveRobotCentric(0,0,0);
    }


    public DcMotorEx getFrontRightMotor() {
        return frontRightMotor;
    }

    public DcMotorEx getFrontLeftMotor() {
        return frontLeftMotor;
    }

    public DcMotorEx getBackLeftMotor() {
        return backLeftMotor;
    }

    public DcMotorEx getBackRightMotor() {
        return backRightMotor;
    }

    public Command driveRobotCentric(){
        return Command.build()
                .requiring(this)
                .setExecute(() ->
                {
                    double forward = -1 * Bindings.getDriverLeftY().getAsDouble();
                    double strafe = 1* Bindings.getDriverLeftX().getAsDouble();
                    double turn = -1 * Bindings.getDriverRightX().getAsDouble();
                    double triggerValue = Bindings.getDriverRightTrigger().getAsDouble();
                    double multiplier = (MINIMUM_SPEED + ((1 - MINIMUM_SPEED) * triggerValue));
                    this.driveRobotCentric(forward * multiplier, strafe * multiplier, turn * multiplier);
                });
    }

    public Command periodic(){
        return Command.build()
                .setExecute(() -> addTelemetry(robot.telemetry));

    }

    public Command driveForward(double driveTimeSeconds, double driveSpeed){
        return driveTimedCommand(driveSpeed, 0, driveTimeSeconds);
    }

    /**
     * Drives robot-centric at a fixed power for a number of seconds, then stops.
     * forward: + is forward. strafe: + is LEFT. Used when Pedro/OTOS isn't trusted yet.
     */
    public Command driveTimedCommand(double forward, double strafe, double seconds){
        ElapsedTime timer = new ElapsedTime();
        return Command.build()
                // Reset in start, not when the command is built (issue 10).
                .setStart(timer::reset)
                .setExecute(() -> this.driveRobotCentric(forward, strafe, 0))
                .setDone(() -> timer.seconds() >= seconds)
                .setEnd(endCondition -> this.stop())
                .requiring(this);
    }

    /** Tells Pedro where the robot is now (for example Pose.zero() at the start of a path). */
    public void setPose(Pose pose){
        follower.setPose(pose);
    }

    /** Follows a Pedro path, updating the follower every loop. Finishes at the end of the path. */
    public Command followCommand(Path path){
        return PedroCommands.follow(follower, path)
                .setExecute(follower::update)
                .requiring(this);
    }

    public Command driveLeft(double driveTimeSeconds, double driveSpeed) {
        return driveTimedCommand(0, driveSpeed, driveTimeSeconds);
    }
}