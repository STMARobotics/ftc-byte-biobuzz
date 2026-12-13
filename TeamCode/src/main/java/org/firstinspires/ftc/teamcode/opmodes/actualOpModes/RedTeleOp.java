package org.firstinspires.ftc.teamcode.opmodes.actualOpModes;

import com.qualcomm.robotcore.eventloop.opmode.TeleOp;

import org.firstinspires.ftc.teamcode.globals.Constants;

/** Red alliance TeleOp. All the logic is in IvyManualOpMode. */
//@TeleOp(name = "Red TeleOp")
public class RedTeleOp extends IvyManualOpMode {
    @Override
    protected Constants.AllianceColor allianceColor() {
        return Constants.AllianceColor.RED;
    }
}
