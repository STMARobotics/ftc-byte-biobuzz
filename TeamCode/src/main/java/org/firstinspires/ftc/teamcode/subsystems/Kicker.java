package org.firstinspires.ftc.teamcode.subsystems;

import static com.pedropathing.ivy.commands.Commands.instant;
import static org.firstinspires.ftc.teamcode.globals.Constants.KICKER_ON_FLOOR;
import static org.firstinspires.ftc.teamcode.globals.Constants.KICKER_SERVO;
import static org.firstinspires.ftc.teamcode.globals.Constants.KICKER_STORED;

import com.pedropathing.ivy.Command;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.Servo;

import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.teamcode.globals.Robot;

/**
 * The kicker servo (an Axon Mini in positional mode). Not created by Robot yet.
 * KICKER_ON_FLOOR and KICKER_STORED are placeholders: find them with Servo Tuning first.
 */
public class Kicker {
    private final Servo kicker;
    private boolean down = false;

    public Kicker(HardwareMap hardwareMap){
        // Nothing is sent to the servo here, because the positions aren't measured yet.
        this.kicker = hardwareMap.get(Servo.class, KICKER_SERVO);
    }

    public void down(){
        kicker.setPosition(KICKER_ON_FLOOR);
        down = true;
    }

    public void store(){
        kicker.setPosition(KICKER_STORED);
        down = false;
    }

    public boolean isDown(){
        return down;
    }

    public Command downCommand(){
        return instant(this::down).requiring(this);
    }

    public Command storeCommand(){
        return instant(this::store).requiring(this);
    }

    /** Adds the kicker's values to telemetry. Called every loop by periodic(). */
    public void addTelemetry(Telemetry telemetry) {
        telemetry.addData("Kicker", down ? "down" : "stored");
    }

    public Command periodic() {
        Robot robot = Robot.getInstance();
        return Command.build()
                .setExecute(() -> addTelemetry(robot.telemetry));
    }
}
