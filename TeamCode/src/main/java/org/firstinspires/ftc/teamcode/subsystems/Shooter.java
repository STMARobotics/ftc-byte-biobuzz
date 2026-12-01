package org.firstinspires.ftc.teamcode.subsystems;

import static org.firstinspires.ftc.teamcode.globals.Constants.FLYWHEEL_MOTOR;
import static org.firstinspires.ftc.teamcode.globals.Constants.FLYWHEEL_TICKS_PER_REV;
import static org.firstinspires.ftc.teamcode.globals.Constants.FRONT_RIGHT_MOTOR;

import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.HardwareMap;

import org.firstinspires.ftc.robotcore.external.Telemetry;

public class Shooter {
    private final DcMotorEx flywheelMotor;
    private double targetRPM;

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
    public boolean isFlywheelReady(){
        return  Math.abs(getCurrentRPMs() - targetRPM) <= 75;//check this num
    }
    public double getCurrentRPMs(){
        return flywheelMotor.getVelocity()/FLYWHEEL_TICKS_PER_REV*60;
    }
    public void telemetry(Telemetry telemetry){
        telemetry.addData("Flywheel RPM", getCurrentRPMs());
        telemetry.addData("Target RPM", targetRPM);
    }

}
