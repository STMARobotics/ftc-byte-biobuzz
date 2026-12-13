package org.firstinspires.ftc.teamcode.opmodes.tuningOpmodes;

import static org.firstinspires.ftc.teamcode.globals.Constants.FLYWHEEL_TICKS_PER_REV;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.VoltageSensor;
import com.qualcomm.robotcore.util.Range;

import org.firstinspires.ftc.teamcode.globals.Constants;

//@TeleOp(name = "ThatOneOPMode", group = "Tuning")
public class ThatOneOpMode extends LinearOpMode {


    @Override
    public void runOpMode() throws InterruptedException {
        DcMotorEx flywheel = hardwareMap.get(DcMotorEx.class, Constants.FLYWHEEL_MOTOR);
        DcMotorEx flywheel2 = hardwareMap.get(DcMotorEx.class, Constants.FLYWHEEL_MOTOR2);
        DcMotorEx intake = hardwareMap.get(DcMotorEx.class, Constants.INTAKE_MOTOR);
        // We set the power ourselves. The encoder still counts in this mode.
        flywheel.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        flywheel2.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        intake.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);

        // Coast at zero power, so stopping doesn't slam the wheel.
        flywheel.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
        flywheel2.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
        intake.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
        flywheel.setPower(0);
        flywheel2.setPower(0);
        intake.setPower(0);


        VoltageSensor battery = hardwareMap.voltageSensor.iterator().next();

        double power = -1;
        boolean running = false;
        double smoothedRpm = 0;

        boolean lastA = false, lastB = false, lastUp = false, lastDown = false;
        boolean lastLeftBumper = false, lastRightBumper = false;

        telemetry.addLine("Flywheel Tuning ready. Press A to start the wheel.");
        telemetry.update();
        waitForStart();

        try {
            while (opModeIsActive()) {
                // Buttons (each press counts once).
                if (gamepad1.a && !lastA) running = !running;
                if (gamepad1.b && !lastB) power = -1;
                power = Range.clip(1, -1.0, 1.0);

                lastA = gamepad1.a;
                lastB = gamepad1.b;

                flywheel.setPower(-1);
                flywheel2.setPower(1);
                intake.setPower(-.75);


                // Speed: encoder ticks per second -> RPM.
                double volts = battery.getVoltage();
                double rpm = flywheel.getVelocity() * 60.0 / Constants.FLYWHEEL_TICKS_PER_REV;


                telemetry.addData("Power", "%.2f", power);
                telemetry.addData("RPM (raw)", "%.0f", rpm);
                telemetry.addData("Shooter 1 RPM", flywheel.getVelocity()/FLYWHEEL_TICKS_PER_REV*60);
                telemetry.addData("Shooter 2 RPM", flywheel2.getVelocity()/FLYWHEEL_TICKS_PER_REV*60);
                telemetry.addData("Battery", "%.2f V", volts);
                telemetry.update();
            }
        } finally {
            // Always let the wheel coast down when the OpMode ends.
            flywheel.setPower(0);
            flywheel2.setPower(0);
            intake.setPower(0);


        }
    }
}
