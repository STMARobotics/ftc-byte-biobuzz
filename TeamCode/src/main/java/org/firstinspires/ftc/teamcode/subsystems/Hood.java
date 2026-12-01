package org.firstinspires.ftc.teamcode.subsystems;

import com.pedropathing.ivy.Command;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.Servo;

import org.firstinspires.ftc.teamcode.globals.Constants;
import org.firstinspires.ftc.teamcode.globals.Robot;

public class Hood {
    Servo hoodServo;
    double targetPosition;

    public Hood(HardwareMap hwMap){
        this.hoodServo = hwMap.get(Servo.class, Constants.HOOD_SERVO);
    }

    public void setPosition(double position){
        this.targetPosition = position;
        this.hoodServo.setPosition(this.targetPosition);
    }

    public void hoodToHome(){
       setPosition(Constants.HOOD_HOME);
    }

    // TODO: 11/30/26 implement me
    public boolean isAtTarget(){
        return true;
    }

    // TODO: 11/30/26 implement me
    public Command homeCommand(){
        return Command.NOOP;
    }

    public Command periodic(){
        Robot robot = Robot.getInstance();
        return Command.build()
                .setExecute(()-> {
                   robot.telemetry.addData("Hood Target Position", this.targetPosition);
                   robot.telemetry.addData("Hood Actual Position", this.hoodServo.getPosition());
                });
    }
}
