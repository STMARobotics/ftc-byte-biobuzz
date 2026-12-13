package org.firstinspires.ftc.teamcode.opmodes.actualOpModes;

import com.qualcomm.robotcore.eventloop.opmode.TeleOp;

import org.firstinspires.ftc.teamcode.globals.Constants;

/** Blue alliance TeleOp. All the logic is in IvyManualOpMode. */
@TeleOp(name = "Main TeleOp")
public class MainTeleOp extends IvyManualOpMode {
    @Override
    protected Constants.AllianceColor allianceColor() {
        return Constants.AllianceColor.BLUE;
    }
}
