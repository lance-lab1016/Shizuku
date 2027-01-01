package com.personal.bgrunner;

import android.view.MotionEvent;
import android.view.Surface;

interface IDisplayService {
    void destroy() = 16777114;
    String start(String component) = 1;
    void stop() = 2;
    void attach(in Surface surface) = 3;
    void detach() = 4;
    oneway void touch(in MotionEvent event, int viewWidth, int viewHeight) = 5;
    boolean isRunning() = 6;
}
