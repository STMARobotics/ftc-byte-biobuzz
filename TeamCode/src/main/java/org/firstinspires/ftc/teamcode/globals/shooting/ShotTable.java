package org.firstinspires.ftc.teamcode.globals.shooting;

import com.qualcomm.robotcore.hardware.HardwareMap;

import org.firstinspires.ftc.teamcode.globals.Constants;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;

/**
 * Turns the Limelight's smoothed ty into a flywheel speed and a hood position.
 *
 * The rows come from TeamCode/src/main/assets/shot_table.json, pasted from the Shot Table Tuner.
 * If the file is missing, empty or broken, the table has one row made from SINGLE_SHOT_RPM and
 * SINGLE_SHOT_HOOD, so every ty gives that one shot. It never crashes the robot.
 */
public class ShotTable {
    public static final String FILE_NAME = "shot_table.json";

    /** Sorted by ty, which the lookup needs. */
    private final TreeMap<Double, ShotParams> table = new TreeMap<>();
    private final boolean singleShot;

    public static class ShotParams {
        public final double rpm;
        public final double hood;

        public ShotParams(double rpm, double hood) {
            this.rpm = rpm;
            this.hood = hood;
        }
    }

    /**
     * Reads the table from the text of a shot_table.json file:
     * {"key": "ty", "rows": [{"ty": 10.0, "rpm": 2800, "hood": 0.25}, ...]}
     */
    public ShotTable(String jsonText) {
        try {
            JSONArray rows = new JSONObject(jsonText).getJSONArray("rows");
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                table.put(row.getDouble("ty"),
                        new ShotParams(row.getDouble("rpm"), row.getDouble("hood")));
            }
        } catch (Exception e) {
            // Broken or empty text, or a row missing a number: don't crash, use the single shot below.
            table.clear();
        }

        // No rows: one shooting position for every ty.
        singleShot = table.isEmpty();
        if (singleShot) {
            table.put(0.0, new ShotParams(Constants.SINGLE_SHOT_RPM, Constants.SINGLE_SHOT_HOOD));
        }
    }

    /** Loads shot_table.json from the app's assets. If it can't be read, uses the single shot. */
    public static ShotTable fromAsset(HardwareMap hardwareMap) {
        StringBuilder text = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                hardwareMap.appContext.getAssets().open(FILE_NAME), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                text.append(line).append('\n');
            }
        } catch (IOException e) {
            text.setLength(0);   // missing file: empty text gives the single shot
        }
        return new ShotTable(text.toString());
    }

    /** True when the table is just the one SINGLE_SHOT row (no file, or no rows in it). */
    public boolean isSingleShot() {
        return singleShot;
    }

    /** How many rows the table has. */
    public int size() {
        return table.size();
    }

    /** The lowest RPM in the table. MIN_LAUNCH_RPM should match it. */
    public double getMinRpms() {
        double min = Double.MAX_VALUE;
        for (ShotParams params : table.values()) {
            min = Math.min(min, params.rpm);
        }
        return min;
    }

    /** Looks up ty, blending between the two closest rows. Off either end, uses the end row. */
    public ShotParams fetchShotParams(double ty) {
        double clampedTy = Math.max(table.firstKey(), Math.min(table.lastKey(), ty));

        Map.Entry<Double, ShotParams> low = table.floorEntry(clampedTy);
        Map.Entry<Double, ShotParams> high = table.ceilingEntry(clampedTy);
        if (low.getKey().equals(high.getKey())) {
            return low.getValue();
        }

        // 0 at low, 1 at high, in between otherwise.
        double fraction = (clampedTy - low.getKey()) / (high.getKey() - low.getKey());
        return new ShotParams(
                low.getValue().rpm + fraction * (high.getValue().rpm - low.getValue().rpm),
                low.getValue().hood + fraction * (high.getValue().hood - low.getValue().hood));
    }
}
