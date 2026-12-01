package org.firstinspires.ftc.teamcode.subsystems;

import static org.firstinspires.ftc.teamcode.globals.Constants.*;

import com.pedropathing.ivy.Command;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.Servo;


import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.teamcode.globals.Robot;

public class Gate {
    private final Servo gate; //double check is the right servo
    boolean open = false;
    public Gate(HardwareMap hardwareMap){
        this.gate = hardwareMap.get(Servo.class, GATE_SERVO);
    }

    public void open(){
        gate.setPosition(GATE_OPEN);//add value to constants later
        this.open = true;
    }
    public void close(){
        gate.setPosition(GATE_CLOSED);//add value to constants later
        this.open = false;
    }

    public boolean isOpen(){
        return this.open;
    }
    // TODO: 11/30/26 implement me
    public Command openCommand(){
        return Command.NOOP;
    }

    // TODO: 11/30/26 implement me
    public Command closeCommand(){
        return Command.NOOP;
    }

    public Command periodic() {
        Robot robot = Robot.getInstance();
        return Command.build()
                .setExecute(() -> {
                   robot.telemetry.addData("Gate Open", this.isOpen());
                });
    }
}
