package com.prtsnote.spanpreview;

import com.prtsnote.spanpreview.client.SpanClientEvents;
import com.prtsnote.spanpreview.client.SpanConfig;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(SpanPreviewMod.MOD_ID)
public final class SpanPreviewMod {
    public static final String MOD_ID = "spanpreview";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    public SpanPreviewMod(FMLJavaModLoadingContext context) {
        context.registerExtensionPoint(
                IExtensionPoint.DisplayTest.class,
                () -> new IExtensionPoint.DisplayTest(
                        () -> IExtensionPoint.DisplayTest.IGNORESERVERONLY,
                        (remoteVersion, isFromServer) -> true
                )
        );

        if (FMLEnvironment.dist == Dist.CLIENT) {
            SpanConfig.load();
            SpanClientEvents.init(context);
        }
    }
}
