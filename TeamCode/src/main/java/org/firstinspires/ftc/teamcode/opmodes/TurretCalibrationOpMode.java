package org.firstinspires.ftc.teamcode.opmodes;

import com.pedropathing.ivy.Scheduler;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.util.ElapsedTime;

import org.firstinspires.ftc.teamcode.globals.Constants;
import org.firstinspires.ftc.teamcode.globals.Robot;
import org.firstinspires.ftc.teamcode.subsystems.Limelight;
import org.firstinspires.ftc.teamcode.subsystems.Turret;

/**
 * Turret Calibration (design doc Task 7, task list T11).
 *
 * Use it to check TURRET_TICKS_PER_DEG, test the angle limits, find which way is positive
 * (so the left/right presets are the right way round), and check that tx is about 0 when the
 * shooter is lined up with the target.
 *
 * It drives the turret through the Turret class, so the angle limits apply.
 * It NEEDS the Turret (T10) and Limelight (T08) classes to be finished: until then
 * the angle and tx shown are placeholders. Raw encoder ticks are read straight from the motor,
 * so those are always real.
 *
 * BEFORE YOU START: put the turret at home. The turret zeroes its encoder when an OpMode
 * starts if nothing has zeroed it since the robot app started.
 *
 * Controls (gamepad 1):
 *   Left stick X   turn the turret slowly (through the Turret class, so the limits apply)
 *   A  go to 0 (home, facing back)   B  go to 90   X  go to -90   Y  go to 150 (the limit)
 */
//@TeleOp(name = "Turret Calibration", group = "Tuning")
public class TurretCalibrationOpMode extends LinearOpMode {

    /** Ignore tiny stick movements. */
    private static final double STICK_DEADBAND = 0.05;

    @Override
    public void runOpMode() throws InterruptedException {
        Constants.OP_MODE_TYPE = Constants.OpModeType.TELEOP;
        Scheduler.reset();
        // The subsystems' periodic commands write telemetry through Robot,
        // so Robot needs this OpMode's telemetry even though we don't call Robot.init.
        Robot.getInstance().telemetry = telemetry;

        Limelight limelight = new Limelight(hardwareMap);
        Turret turret = new Turret(hardwareMap, limelight);
        limelight.pipelineSwitcher(Constants.ALLIANCE_COLOR == Constants.AllianceColor.RED
                ? Constants.RED_PIPELINE : Constants.BLUE_PIPELINE);

        // Read raw ticks straight from the motor, so they're real even before Turret is finished.
        DcMotorEx turretMotor = hardwareMap.get(DcMotorEx.class, Constants.TURRET_MOTOR);

        Scheduler.schedule(turret.periodic(), limelight.periodic());

        ElapsedTime loopTimer = new ElapsedTime();
        double lastTime = 0;

        telemetry.addLine("Put the turret at HOME before pressing start.");
        telemetry.update();
        waitForStart();
        loopTimer.reset();

        while (opModeIsActive()) {
            double now = loopTimer.seconds();
            double dt = now - lastTime;
            lastTime = now;

            // Stick: move the target angle a little each loop.
            double stick = gamepad1.left_stick_x;
            if (Math.abs(stick) > STICK_DEADBAND) {
                turret.setTargetAngle(turret.getTargetDeg()
                        + stick * Constants.TURRET_MANUAL_DEG_PER_S * dt);
            }

            // Buttons: jump to a known angle.
            if (gamepad1.a) turret.setTargetAngle(0);
            if (gamepad1.b) turret.setTargetAngle(90);
            if (gamepad1.x) turret.setTargetAngle(-90);
            if (gamepad1.y) turret.setTargetAngle(Constants.TURRET_MAX_DEG);

            Scheduler.execute();

            telemetry.addData("Turret angle (deg)", "%.1f", turret.getAngleDeg());
            telemetry.addData("Target angle (deg)", "%.1f", turret.getTargetDeg());
            telemetry.addData("Raw encoder ticks", turretMotor.getCurrentPosition());
            telemetry.addData("Ticks per degree (constant)", Constants.TURRET_TICKS_PER_DEG);
            telemetry.addData("Limits (deg)", "%.0f to %.0f",
                    Constants.TURRET_MIN_DEG, Constants.TURRET_MAX_DEG);
            telemetry.addData("Sees target", limelight.hasValidTarget());
            telemetry.addData("tx", "%.2f", limelight.getTx());
            telemetry.addLine();
            telemetry.addLine("Stick X: turn   A: 0   B: 90   X: -90   Y: 150");
            telemetry.update();
        }
    }
}
