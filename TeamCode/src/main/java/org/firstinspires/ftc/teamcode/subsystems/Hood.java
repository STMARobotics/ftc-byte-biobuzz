package org.firstinspires.ftc.teamcode.subsystems;

import com.pedropathing.ivy.Command;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.Servo;

import org.firstinspires.ftc.teamcode.globals.Constants;
import org.firstinspires.ftc.teamcode.globals.Robot;
import static com.pedropathing.ivy.commands.Commands.instant;
import org.firstinspires.ftc.robotcore.external.Telemetry;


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

    public boolean isAtTarget(){
         return  (this.hoodServo.getPosition() - Constants.HOOD_TOLERANCE) <= this.targetPosition  && this.targetPosition <= (this.hoodServo.getPosition() + Constants.HOOD_TOLERANCE);
    }

    public Command homeCommand(){
        return instant(this::hoodToHome);
    }

    /** Adds the hood's values to telemetry. Called every loop by periodic(). */
    public void addTelemetry(Telemetry telemetry) {
        // getPosition() is the last position SENT to the servo, not where the hood really is.
        telemetry.addData("Hood", "target %.2f  sent %.2f", this.targetPosition, this.hoodServo.getPosition());
    }

    public Command periodic(){
        Robot robot = Robot.getInstance();
        return Command.build()
                .setExecute(() -> addTelemetry(robot.telemetry));
    }
}
