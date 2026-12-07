package org.firstinspires.ftc.teamcode.subsystems;

import static org.firstinspires.ftc.teamcode.globals.Constants.BLUE_PIPELINE;
import static org.firstinspires.ftc.teamcode.globals.Constants.LIMELIGHT;
import static org.firstinspires.ftc.teamcode.globals.Constants.LIMELIGHT_POLL_HZ;
import static org.firstinspires.ftc.teamcode.globals.Constants.LOST_TIMEOUT_S;
import static org.firstinspires.ftc.teamcode.globals.Constants.RED_PIPELINE;
import static org.firstinspires.ftc.teamcode.globals.Constants.TAG_SWITCH_AREA_RATIO;
import static org.firstinspires.ftc.teamcode.globals.Constants.TY_ALPHA;

import com.pedropathing.ivy.Command;
import com.qualcomm.hardware.limelightvision.LLResult;
import com.qualcomm.hardware.limelightvision.LLResultTypes;
import com.qualcomm.hardware.limelightvision.Limelight3A;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.util.ElapsedTime;

import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.teamcode.globals.Constants;
import org.firstinspires.ftc.teamcode.globals.Robot;

import java.util.List;

/**
 * The only class that reads the camera. Once per loop, periodic() reads the latest result,
 * picks which tag to use, and saves that tag's numbers. Everything else uses the getters.
 */
public class Limelight {
    private final Limelight3A limelight;
    /** The pipeline we last switched to. Results from any other pipeline are ignored. */
    private int expectedPipeline;
    /** Whether the chosen tag was in the last frame. */
    private boolean hasTarget = false;
    /** ID of the chosen tag. -1 means none. */
    private int tagId = -1;
    private double tx;
    private double ty;
    private double area;
    /** Timestamp of the last frame we used. NaN means none yet. */
    private double frameTime = Double.NaN;
    /** Smoothed ty. Only holds a real value when hasTy is true. */
    private double filteredTy;
    private boolean hasTy = false;
    /** Restarts every time the tag is seen. */
    private final ElapsedTime sinceSeen = new ElapsedTime();

    public Limelight(HardwareMap hardwareMap){
        this.limelight = hardwareMap.get(Limelight3A.class, LIMELIGHT);
        limelight.setPollRateHz(LIMELIGHT_POLL_HZ);
        limelight.start();
        // Start on our alliance's pipeline, so the camera and expectedPipeline always agree.
        pipelineSwitcher(Constants.ALLIANCE_COLOR == Constants.AllianceColor.RED
                ? RED_PIPELINE : BLUE_PIPELINE);
    }

    /** Switches the camera pipeline (0 = blue, 1 = red) and forgets the old target. */
    public void pipelineSwitcher(int pipeline){
        limelight.pipelineSwitch(pipeline);
        expectedPipeline = pipeline;
        // Anything seen so far was from the old pipeline.
        hasTarget = false;
        tagId = -1;
    }

    // TODO T10: remove once Turret uses getTx(). This reads ty (up/down), not tx (left/right).
    public double getTargetOffset(){
        return hasTarget ? ty : Double.NaN;
    }

    public boolean hasValidTarget(){
        return hasTarget;
    }

    public int getTagId(){
        return tagId;
    }

    public double getTx(){
        return tx;
    }

    public double getTy(){
        return ty;
    }

    public double getFrameTime(){
        return frameTime;
    }

    public double getFilteredTy(){
        return filteredTy;
    }

    /**
     * Picks the closest tag (biggest in the image), but sticks with the tag we were already
     * using unless another one looks clearly bigger. Then saves the chosen tag's numbers.
     */
    private void pickTag(List<LLResultTypes.FiducialResult> tags) {
        LLResultTypes.FiducialResult biggest = null;
        LLResultTypes.FiducialResult current = null;

        for (LLResultTypes.FiducialResult tag : tags) {
            if (biggest == null || tag.getTargetArea() > biggest.getTargetArea()) {
                biggest = tag;                       // biggest in the image = closest
            }
            if (tag.getFiducialId() == tagId) {
                current = tag;                       // the tag we were already using
            }
        }

        // Stick with the current tag unless another looks clearly bigger.
        LLResultTypes.FiducialResult chosen = biggest;
        if (current != null
                && biggest.getTargetArea() < current.getTargetArea() * TAG_SWITCH_AREA_RATIO) {
            chosen = current;
        }

        // A different tag, or an old smoothed value: restart the smoothing.
        if (chosen.getFiducialId() != tagId || sinceSeen.seconds() > LOST_TIMEOUT_S) {
            hasTy = false;
        }
        tagId = chosen.getFiducialId();
        tx = chosen.getTargetXDegrees();
        ty = chosen.getTargetYDegrees();
        area = chosen.getTargetArea();
        hasTarget = true;
        sinceSeen.reset();
    }

    /** Reads the latest camera result and updates the saved tag. Steps match Task 4. */
    private void update() {
        LLResult result = limelight.getLatestResult();

        // Ignore bad results, and results still coming from the old pipeline.
        if (result == null || !result.isValid() || result.getPipelineIndex() != expectedPipeline) {
            hasTarget = false;
            return;
        }

        // Same frame as last loop: change nothing.
        double newTime = result.getTimestamp();
        if (newTime == frameTime) {
            return;
        }
        frameTime = newTime;

        List<LLResultTypes.FiducialResult> tags = result.getFiducialResults();
        if (tags == null || tags.isEmpty()) {
            hasTarget = false;
            return;
        }
        pickTag(tags);

        // Smooth ty: move part of the way toward the new reading.
        if (!hasTy) {
            filteredTy = ty;
            hasTy = true;
        } else {
            filteredTy = filteredTy + TY_ALPHA * (ty - filteredTy);
        }
    }

    /** Adds the Limelight's values to telemetry. Called every loop by periodic(). */
    public void addTelemetry(Telemetry telemetry) {
        if (hasTarget) {
            telemetry.addData("Limelight", "tag %d  tx %.1f  ty %.1f  fty %.1f",
                    tagId, tx, ty, filteredTy);
        } else {
            telemetry.addData("Limelight", "no target (pipeline %d)", expectedPipeline);
        }
    }

    /** Runs every loop with no requirements. */
    public Command periodic(){
        Robot robot = Robot.getInstance();
        return Command.build()
                .setExecute(() -> {
                    update();
                    addTelemetry(robot.telemetry);
                });
    }
}
