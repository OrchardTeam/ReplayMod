package com.replaymod.core.gui;

import com.replaymod.editor.gui.MarkerProcessor;
import com.replaymod.replaystudio.PacketData;
import com.replaymod.editor.gui.MarkerProcessor;
import com.replaymod.replaystudio.io.ReplayInputStream;
import com.replaymod.editor.gui.MarkerProcessor;
import com.replaymod.replaystudio.io.ReplayOutputStream;
import com.replaymod.editor.gui.MarkerProcessor;
import com.replaymod.replaystudio.replay.ReplayFile;
import com.replaymod.editor.gui.MarkerProcessor;
import com.replaymod.replaystudio.replay.ReplayMetaData;
import com.replaymod.editor.gui.MarkerProcessor;
import com.replaymod.replaystudio.replay.ZipReplayFile;
import com.replaymod.editor.gui.MarkerProcessor;
import com.replaymod.replaystudio.studio.ReplayStudio;
import com.replaymod.editor.gui.MarkerProcessor;
import de.johni0702.minecraft.gui.container.AbstractGuiScreen;
import com.replaymod.editor.gui.MarkerProcessor;
import de.johni0702.minecraft.gui.container.GuiPanel;
import com.replaymod.editor.gui.MarkerProcessor;
import de.johni0702.minecraft.gui.container.GuiScreen;
import com.replaymod.editor.gui.MarkerProcessor;
import de.johni0702.minecraft.gui.element.GuiButton;
import com.replaymod.editor.gui.MarkerProcessor;
import de.johni0702.minecraft.gui.element.GuiLabel;
import com.replaymod.editor.gui.MarkerProcessor;
import de.johni0702.minecraft.gui.layout.CustomLayout;
import com.replaymod.editor.gui.MarkerProcessor;
import de.johni0702.minecraft.gui.layout.HorizontalLayout;
import com.replaymod.editor.gui.MarkerProcessor;
import de.johni0702.minecraft.gui.layout.VerticalLayout;

import com.replaymod.editor.gui.MarkerProcessor;
import com.replaymod.eagler.File;
import com.replaymod.editor.gui.MarkerProcessor;
import java.io.EOFException;
import com.replaymod.editor.gui.MarkerProcessor;
import java.io.IOException;
import com.replaymod.editor.gui.MarkerProcessor;
import java.util.ArrayList;
import com.replaymod.editor.gui.MarkerProcessor;
import java.util.List;

public class RestoreReplayGui extends AbstractGuiScreen<RestoreReplayGui> {

    public final GuiScreen parent;
    public final File file;
    public final GuiPanel textPanel = new GuiPanel().setLayout(new VerticalLayout().setSpacing(3));
    public final GuiPanel buttonPanel = new GuiPanel().setLayout(new HorizontalLayout().setSpacing(5));
    public final GuiPanel contentPanel = new GuiPanel(this).addElements(new VerticalLayout.Data(0.5),
            textPanel, buttonPanel).setLayout(new VerticalLayout().setSpacing(20));
    public final GuiButton yesButton = new GuiButton(buttonPanel).setSize(150, 20).setI18nLabel("gui.yes");
    public final GuiButton noButton = new GuiButton(buttonPanel).setSize(150, 20).setI18nLabel("gui.no");

    public RestoreReplayGui(GuiScreen parent, File file) {
        this.parent = parent;
        this.file = file;

        textPanel.addElements(new VerticalLayout.Data(0.5),
                    new GuiLabel().setI18nText("replaymod.gui.restorereplay1"),
                    new GuiLabel().setI18nText("replaymod.gui.restorereplay2", file.getName().substring(0, file.getName().lastIndexOf('.'))),
                    new GuiLabel().setI18nText("replaymod.gui.restorereplay3"));
        yesButton.onClick(() -> {
            try {
                ReplayFile replayFile = new ZipReplayFile(new ReplayStudio(), null, file);
                ReplayMetaData metaData = replayFile.getMetaData();
                if (metaData != null && metaData.getDuration() == 0) {
                    // Try to restore replay duration
                    // We need to re-write the packet data in case there are any incomplete packets dangling at the end
                    List<PacketData> packets = new ArrayList<>();
                    try (ReplayInputStream in = replayFile.getPacketData()) {
                        while (true) {
                            packets.add(in.readPacket());
                        }
                    } catch (EOFException e) {
                        // Reached the end of what was saved
                    }
                    try (ReplayOutputStream out = replayFile.writePacketData()) {
                        for (PacketData last : packets) {
                            metaData.setDuration((int) last.getTime());
                            out.write(last);
                        }
                    } catch (Throwable t) {
                        t.printStackTrace();
                    }
                    // Write back the actual duration
                    replayFile.writeMetaData(metaData);
                }
                replayFile.save();
                replayFile.close();
                MarkerProcessor.apply(file);
            } catch (IOException e) {
                e.printStackTrace();
            }
            parent.display();
        });
        noButton.onClick(() -> {
            try {
                File tmp = new File(file.getParentFile(), file.getName() + ".tmp");
                tmp.deleteAll();
            } catch (RuntimeException e) {
                e.printStackTrace();
            }
            parent.display();
        });

        setLayout(new CustomLayout<RestoreReplayGui>() {
            @Override
            protected void layout(RestoreReplayGui container, int width, int height) {
                pos(contentPanel, width / 2 - width(contentPanel) / 2, height / 2 - height(contentPanel) / 2);
            }
        });
    }

    @Override
    protected RestoreReplayGui getThis() {
        return this;
    }
}
