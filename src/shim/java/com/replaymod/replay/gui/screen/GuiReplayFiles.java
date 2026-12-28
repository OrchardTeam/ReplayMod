package com.replaymod.replay.gui.screen;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.replaymod.core.ReplayMod;
import com.replaymod.eagler.File;
import de.johni0702.minecraft.gui.element.GuiLabel;
import de.johni0702.minecraft.gui.popup.GuiYesNoPopup;
import de.johni0702.minecraft.gui.utils.Colors;
import java.io.IOException;
import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import net.lax1dude.eaglercraft.v1_8.internal.FileChooserResult;
import net.minecraft.client.Minecraft;

public class GuiReplayFiles {
    public static void open(GuiReplayViewer viewer, File selected) {
        GuiYesNoPopup popup = GuiYesNoPopup.open(viewer,
                new GuiLabel().setText(selected == null ? "Import a .mcpr replay" : "Download the selected replay, or import one?").setColor(Colors.BLACK)
        ).setYesLabel("Import").setNoLabel(selected == null ? "Cancel" : "Download");
        Futures.addCallback(popup.getFuture(), new FutureCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean load) {
                if (load) {
                    EagRuntime.displayFileChooser(null, "mcpr");
                    ReplayMod.instance.runLater(() -> receive(viewer));
                } else if (selected != null) {
                    try {
                        EagRuntime.downloadFileWithName(selected.getName(), selected.read());
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
            }

            @Override
            public void onFailure(Throwable t) {
                t.printStackTrace();
            }
        });
    }

    private static void receive(GuiReplayViewer viewer) {
        if (Minecraft.getMinecraft().currentScreen != viewer.toMinecraft()) {
            return;
        }
        FileChooserResult result = EagRuntime.getFileChooserResult();
        if (result == null) {
            ReplayMod.instance.runLater(() -> receive(viewer));
            return;
        }
        EagRuntime.clearFileChooserResult();
        String name = result.fileName.endsWith(".mcpr") ? result.fileName : result.fileName + ".mcpr";
        try {
            new File(ReplayMod.instance.getReplayFolder(), name).write(result.fileData);
        } catch (IOException e) {
            e.printStackTrace();
        }
        viewer.list.load();
    }
}
