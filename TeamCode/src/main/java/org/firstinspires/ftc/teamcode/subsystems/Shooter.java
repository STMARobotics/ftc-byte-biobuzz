package org.firstinspires.ftc.teamcode.subsystems;

import static org.firstinspires.ftc.teamcode.globals.Constants.FLYWHEEL_MOTOR;
import static org.firstinspires.ftc.teamcode.globals.Constants.FLYWHEEL_TICKS_PER_REV;

import com.pedropathing.ivy.Command;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.VoltageSensor;

import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.teamcode.globals.Constants;
import org.firstinspires.ftc.teamcode.globals.Robot;

public class Shooter {
    private final DcMotorEx flywheelMotor;
    private double targetRPM;

    private VoltageSensor battery;

    public Shooter(HardwareMap hardwareMap){
        this.flywheelMotor = hardwareMap.get(DcMotorEx.class, FLYWHEEL_MOTOR);
    }
    public void setRPM(double RPM){
        flywheelMotor.setVelocity(RPM*FLYWHEEL_TICKS_PER_REV/60);
        targetRPM = RPM;
    }
    public void stop(){
        flywheelMotor.setVelocity(0);
        targetRPM =0;
    }
    // TODO: 11/30/26 implement me
    public boolean isFlywheelReady(){
        return  Math.abs(getCurrentRPMs() - targetRPM) <= Constants.FLYWHEEL_RPM_TOLERANCE;
    }
    public double getCurrentRPMs(){
        return flywheelMotor.getVelocity()/FLYWHEEL_TICKS_PER_REV*60;
    }
    public void telemetry(Telemetry telemetry){
        telemetry.addData("Flywheel RPM", getCurrentRPMs());
        telemetry.addData("Target RPM", targetRPM);
    }

    // TODO: 11/30/26 implement me
    public void idle(){}

    // TODO: 11/30/26 implement me
    public Command spinUpCommand(){
        return Command.NOOP;
    }

    // TODO: 11/30/26 implement me
    public Command idleCommand() {
        return Command.NOOP;
    }
    // TODO: 11/30/26 implement me
    public Command periodic(){
        Robot robot = Robot.getInstance();
        return Command.build()
                .setExecute(() ->
                {
                    robot.telemetry.addLine("SHOOTER Needs to be IMPLEMENTED");
                });
    }
}
