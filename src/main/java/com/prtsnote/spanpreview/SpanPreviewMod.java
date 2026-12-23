package com.prtsnote.spanpreview;

import com.prtsnote.spanpreview.client.SpanClientEvents;
import com.prtsnote.spanpreview.client.SpanConfig;
import net.fabricmc.api.ClientModInitializer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class SpanPreviewMod implements ClientModInitializer {
    public static final String MOD_ID = "spanpreview";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        SpanConfig.load();
        SpanClientEvents.init();
    }
}
