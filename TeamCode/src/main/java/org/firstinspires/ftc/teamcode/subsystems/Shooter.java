package org.firstinspires.ftc.teamcode.subsystems;

import static com.pedropathing.ivy.commands.Commands.instant;
import static org.firstinspires.ftc.teamcode.globals.Constants.FLYWHEEL_KP;
import static org.firstinspires.ftc.teamcode.globals.Constants.FLYWHEEL_KS;
import static org.firstinspires.ftc.teamcode.globals.Constants.FLYWHEEL_KV;
import static org.firstinspires.ftc.teamcode.globals.Constants.FLYWHEEL_MOTOR;
import static org.firstinspires.ftc.teamcode.globals.Constants.FLYWHEEL_MOTOR2;
import static org.firstinspires.ftc.teamcode.globals.Constants.FLYWHEEL_NOMINAL_VOLTAGE;
import static org.firstinspires.ftc.teamcode.globals.Constants.FLYWHEEL_TICKS_PER_REV;

import com.pedropathing.ivy.Command;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.VoltageSensor;

import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.teamcode.globals.Constants;
import org.firstinspires.ftc.teamcode.globals.Robot;

public class Shooter {
    private final DcMotorEx flywheelMotor;
    private final DcMotorEx flywheelMotor2;
    private double targetRPM;

    private VoltageSensor battery;

    public Shooter(HardwareMap hardwareMap){
        this.flywheelMotor = hardwareMap.get(DcMotorEx.class, FLYWHEEL_MOTOR);
        this.flywheelMotor2 = hardwareMap.get(DcMotorEx.class, FLYWHEEL_MOTOR2);
        this.flywheelMotor.setDirection(DcMotorSimple.Direction.REVERSE);
        this.flywheelMotor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        this.flywheelMotor2.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        this.flywheelMotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
        this.flywheelMotor2.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
        this.battery = hardwareMap.voltageSensor.iterator().next();
    }
    public void setRPM(double RPM){
        targetRPM = RPM;
    }
    public void stop(){
        targetRPM =0;
    }
    public boolean isFlywheelReady(){
        return  (targetRPM > 0 && (Math.abs(getCurrentRPMs() - targetRPM) <= Constants.FLYWHEEL_RPM_TOLERANCE || getCurrentRPMs() > targetRPM));
    }
    public double getCurrentRPMs(){
       double motor1RPM= flywheelMotor.getVelocity()/FLYWHEEL_TICKS_PER_REV*60;
         double motor2RPM = flywheelMotor2.getVelocity()/FLYWHEEL_TICKS_PER_REV*60;
        return (motor1RPM * motor2RPM)/2;
    }
    /** Adds the flywheel's values to telemetry. Called every loop by periodic(). */
    public void addTelemetry(Telemetry telemetry){
        telemetry.addData("Shooter 1 RPM", "%.0f / %.0f (now / target) - power: %.0f", flywheelMotor.getVelocity()/FLYWHEEL_TICKS_PER_REV*60,this.targetRPM, flywheelMotor.getPower());
        telemetry.addData("Shooter 2 RPM", "%.0f / %.0f (now / target) - power: %.0f", flywheelMotor2.getVelocity()/FLYWHEEL_TICKS_PER_REV*60,this.targetRPM, flywheelMotor2.getPower());
        telemetry.addData("Is Ready To Shoot", "%b ", this.isFlywheelReady());
    }

    public void idle(){
        setRPM(Constants.FLYWHEEL_IDLE_RPM);
    }

    public Command spinUpCommand(){
        return instant(() -> this.setRPM(Constants.MIN_LAUNCH_RPM));
    }

    public Command idleCommand() {
        return instant(this::idle);
    }
    public Command periodic(){
        Robot robot = Robot.getInstance();
        return Command.build()
                .setExecute(() ->
                {   double power = 0;
                    if (targetRPM > 0) {
                        double feedForward = FLYWHEEL_KS + FLYWHEEL_KV * targetRPM;
                        double feedBack = FLYWHEEL_KP * (targetRPM - getCurrentRPMs());
                        power = (feedForward + feedBack) * FLYWHEEL_NOMINAL_VOLTAGE / battery.getVoltage();
                        if (power < 0) {
                            power = 0;
                        } else if (power > 1){
                            power = 1;
                        }
                    }
                    // Always send the power, even when it's 0. Otherwise, after stop() or idle()
                    // the motor would keep running at its last power.
                    this.flywheelMotor.setPower(power);
                    this.flywheelMotor2.setPower(power);

                    addTelemetry(robot.telemetry);
                });
    }
}
