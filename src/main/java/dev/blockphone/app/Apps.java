package dev.blockphone.app;

import java.util.List;

public final class Apps {
    public static final PhoneApp BROWSER = new BrowserApp();
    public static final PhoneApp CAMERA = new CameraApp();
    public static final List<PhoneApp> ALL = List.of(BROWSER, CAMERA);

    private Apps() {}
}
