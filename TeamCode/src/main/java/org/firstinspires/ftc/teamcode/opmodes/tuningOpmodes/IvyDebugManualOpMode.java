package org.firstinspires.ftc.teamcode.opmodes.tuningOpmodes;

import com.pedropathing.ivy.Scheduler;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.util.ElapsedTime;

import org.firstinspires.ftc.teamcode.globals.controls.Bindings;
import org.firstinspires.ftc.teamcode.globals.Constants;
import org.firstinspires.ftc.teamcode.globals.Robot;
import org.firstinspires.ftc.teamcode.subsystems.Drive;

/**
 * A copy of IvyManualOpMode with extra telemetry, for finding out why the robot won't drive.
 *
 * Push the driver's left stick and read the "DEBUG" lines on the Driver Station:
 *   Loop count not going up         -> the loop is stuck inside Scheduler.execute()
 *   Raw gamepad1 values stay 0      -> the driver's controller isn't gamepad 1 (press Start + A on it)
 *   Raw changes but Bindings is 0   -> Bindings is reading a different gamepad than this OpMode
 *   Both change but Drive forward 0 -> the drive command isn't running
 *   Drive forward changes but the motor powers stay 0 -> the problem is between Pedro and the motors
 */
//@TeleOp(name = "IvyDebugManualOpMode")
public class IvyDebugManualOpMode extends LinearOpMode {

    @Override
    public void runOpMode() throws InterruptedException {
        Constants.OP_MODE_TYPE = Constants.OpModeType.TELEOP;
        Scheduler.reset();

        telemetry.addLine("DEBUG: starting Robot.init...");
        telemetry.update();

        Robot.getInstance().init(this);

        telemetry.addLine("DEBUG: Robot.init finished. Press Play.");
        telemetry.update();

        waitForStart();

        int loops = 0;
        ElapsedTime loopTimer = new ElapsedTime();

        while (opModeIsActive()) {
            double loopMs = loopTimer.milliseconds();
            loopTimer.reset();
            loops++;

            Drive drive = Robot.getInstance().drive;

            // The DEBUG lines are added before Scheduler.execute(), so they show at the top.
            // The drive values are from the end of the previous loop.
            telemetry.addData("DEBUG Loop count", loops);
            telemetry.addData("DEBUG Loop time (ms)", "%.1f", loopMs);

            // Straight from the gamepad this OpMode was given.
            telemetry.addData("DEBUG Raw gamepad1 left X / left Y / right X", "%.2f / %.2f / %.2f",
                    gamepad1.left_stick_x, gamepad1.left_stick_y, gamepad1.right_stick_x);
            telemetry.addData("DEBUG Raw gamepad1 right trigger", "%.2f", gamepad1.right_trigger);
            telemetry.addData("DEBUG Raw gamepad2 left Y", "%.2f", gamepad2.left_stick_y);

            // What the drive command reads, through Bindings.
            // (Bindings flips left Y, so pushing up should be positive here and negative above.)
            telemetry.addData("DEBUG Bindings driver left X / left Y / right X", "%.2f / %.2f / %.2f",
                    Bindings.getDriverLeftX().getAsDouble(),
                    Bindings.getDriverLeftY().getAsDouble(),
                    Bindings.getDriverRightX().getAsDouble());

            // What the drive command last sent to Pedro.
            if (drive == null) {
                telemetry.addLine("DEBUG Robot.drive is NULL");
            } else {
                telemetry.addData("DEBUG Drive forward / strafe / turn", "%.2f / %.2f / %.2f",
                        drive.getForward(), drive.getStrafe(), drive.getTurn());
                telemetry.addData("DEBUG Motor power FL / FR / BL / BR", "%.2f / %.2f / %.2f / %.2f",
                        drive.getFrontLeftMotor().getPower(),
                        drive.getFrontRightMotor().getPower(),
                        drive.getBackLeftMotor().getPower(),
                        drive.getBackRightMotor().getPower());
            }
            telemetry.addLine("--------");

            // Same as IvyManualOpMode from here.
            Bindings.update();
            Scheduler.execute();
            telemetry.update();
        }
    }
}
