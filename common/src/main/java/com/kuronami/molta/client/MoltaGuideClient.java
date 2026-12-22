package com.kuronami.molta.client;

public final class MoltaGuideClient {
    private MoltaGuideClient() {
    }

    public static void openManual() {
        com.kuronami.guide.api.client.GuideClientApi.openBook("molta:molta");
    }
}
