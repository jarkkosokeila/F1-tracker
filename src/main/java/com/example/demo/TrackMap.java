package com.example.demo;

import com.vaadin.flow.component.ClientCallable;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.dependency.JsModule;

/**
 * Flow wrapper around the {@code <track-map>} custom element. Pushes track and
 * location data to the browser, which handles interpolation and animation, and
 * receives a callback when the next batch of data is needed.
 */
@Tag("track-map")
@JsModule("./track-map.ts")
public class TrackMap extends Component {

    private Runnable nextBatchHandler = () -> {
    };

    public void setNextBatchHandler(Runnable handler) {
        this.nextBatchHandler = handler;
    }

    public void loadTrack(String svgPath, Track.Calibration calibration) {
        getElement().callJsFunction("loadTrack", svgPath,
                calibration.rotationQuarterTurns(),
                calibration.flipX(), calibration.flipY());
    }

    public void setDataBounds(double minX, double minY, double maxX, double maxY) {
        getElement().callJsFunction("setDataBounds", minX, minY, maxX, maxY);
    }

    public void startPlayback(double speed) {
        getElement().callJsFunction("startPlayback", speed);
    }

    public void pushBatch(String batchJson) {
        getElement().callJsFunction("pushBatch", batchJson);
    }

    public void stop() {
        getElement().callJsFunction("stop");
    }

    @ClientCallable
    public void requestNextBatch() {
        nextBatchHandler.run();
    }
}
