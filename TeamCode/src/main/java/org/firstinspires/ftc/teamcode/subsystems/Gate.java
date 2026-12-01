package org.firstinspires.ftc.teamcode.subsystems;

import static org.firstinspires.ftc.teamcode.globals.Constants.*;

import com.pedropathing.ivy.Command;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.Servo;


import org.firstinspires.ftc.teamcode.globals.Robot;
import static com.pedropathing.ivy.commands.Commands.instant;


public class Gate {
    private final Servo gate; //double check is the right servo
    boolean open = false;
    public Gate(HardwareMap hardwareMap){
        this.gate = hardwareMap.get(Servo.class, GATE_SERVO);
        this.close();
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
    public Command openCommand(){
        return instant(this::open);

    }

    public Command closeCommand(){
        return instant(this::close);
    }

    public Command periodic() {
        Robot robot = Robot.getInstance();
        return Command.build()
                .setExecute(() -> {
                   robot.telemetry.addData("Gate Open", this.isOpen());
                });
    }
}
