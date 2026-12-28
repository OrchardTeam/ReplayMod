package com.replaymod.extras.youtube;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.replaymod.core.ReplayMod;
import com.replaymod.core.SettingsRegistry;
import com.replaymod.core.utils.Utils;
import com.replaymod.eagler.File;
import com.replaymod.eagler.Images;
import com.replaymod.eagler.RenderedVideo;
import com.replaymod.render.RenderSettings;
import de.johni0702.minecraft.gui.GuiRenderer;
import de.johni0702.minecraft.gui.RenderInfo;
import de.johni0702.minecraft.gui.container.GuiPanel;
import de.johni0702.minecraft.gui.container.GuiScreen;
import de.johni0702.minecraft.gui.element.*;
import de.johni0702.minecraft.gui.element.advanced.GuiDropdownMenu;
import de.johni0702.minecraft.gui.element.advanced.GuiProgressBar;
import de.johni0702.minecraft.gui.element.advanced.GuiTextArea;
import de.johni0702.minecraft.gui.layout.CustomLayout;
import de.johni0702.minecraft.gui.layout.VerticalLayout;
import java.io.ByteArrayInputStream;
import lombok.RequiredArgsConstructor;
import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import net.lax1dude.eaglercraft.v1_8.internal.FileChooserResult;
import net.lax1dude.eaglercraft.v1_8.opengl.ImageData;
import net.minecraft.client.resources.I18n;
import org.lwjgl.util.ReadableDimension;

import static java.util.Arrays.asList;

@RequiredArgsConstructor
public class GuiYoutubeUpload extends GuiScreen {
    private final GuiScreen previousScreen;
    private final File videoFile;
    private final int videoFrames;
    private final RenderSettings settings;
    private String thumbnailFormat;
    private byte[] thumbnailImage;

    public final Runnable inputValidation = new Runnable() {
        @Override
        public void run() {
            String problem = null;

            if (clientIdField.getText().trim().isEmpty()) problem = "replaymod.gui.youtubeclientid.empty";
            if (nameField.getText().isEmpty()) problem = "replaymod.gui.titleempty";
            if (thumbnailImage != null) {
                if (thumbnailImage.length > 1024 * 1024 * 2) problem = "replaymod.gui.videothumbnailtoolarge";
                if (!asList("jpeg", "png").contains(thumbnailFormat)) problem = "replaymod.gui.videothumbnailformat";
            }

            if (upload == null) {
                if (problem == null) {
                    uploadButton.setEnabled();
                    uploadButton.setTooltip(null);
                } else {
                    uploadButton.setDisabled();
                    uploadButton.setTooltip(new GuiTooltip().setI18nText(problem));
                }
            }
        }
    };

    public final GuiTextField nameField = new GuiTextField().setI18nHint("replaymod.gui.videotitle")
            .onTextChanged(s -> inputValidation.run());

    public final GuiTextArea descriptionField = new GuiTextArea().setMaxCharCount(Integer.MAX_VALUE)
            .setMaxTextWidth(Integer.MAX_VALUE).setMaxTextHeight(Integer.MAX_VALUE);
    {
        descriptionField.setText(new String[]{I18n.format("replaymod.gui.videodescription")});
    }

    public final GuiTextField tagsField = new GuiTextField().setI18nHint("replaymod.gui.videotags");

    public final GuiTextField clientIdField = new GuiTextField().setI18nHint("replaymod.gui.youtubeclientid")
            .setMaxLength(200).setText(ReplayMod.instance.getSettingsRegistry().get(YoutubeUpload.CLIENT_ID))
            .onTextChanged(s -> inputValidation.run());

    {
        nameField.setNext(descriptionField)
                .getNext().setNext(tagsField)
                .getNext().setNext(clientIdField)
                .getNext().setNext(nameField);
    }

    public final GuiProgressBar progressBar = new GuiProgressBar();

    public final GuiPanel leftPanel = new GuiPanel(this).setLayout(new CustomLayout<GuiPanel>() {
        @Override
        protected void layout(GuiPanel container, int width, int height) {
            size(nameField, width, 20);
            size(descriptionField, width, height - 120);
            size(tagsField, width, 20);
            size(clientIdField, width, 20);
            size(progressBar, width, 20);

            pos(nameField, 0, 0);
            pos(descriptionField, 0, 30);
            pos(tagsField, 0, height - 80);
            pos(clientIdField, 0, height - 50);
            pos(progressBar, 0, height - 20);
        }
    }).addElements(null, nameField, descriptionField, tagsField, clientIdField, progressBar);

    public final GuiDropdownMenu<VideoVisibility> visibilityDropdown = new GuiDropdownMenu<VideoVisibility>()
            .setSize(200, 20).setValues(VideoVisibility.values()).setSelected(VideoVisibility.PUBLIC);

    public final GuiButton thumbnailButton = new GuiButton().onClick(new Runnable() {
        @Override
        public void run() {
            EagRuntime.displayFileChooser(null, "png,jpg,jpeg");
            ReplayMod.instance.runLater(() -> receiveThumbnail());
        }
    }).setSize(200, 20).setI18nLabel("replaymod.gui.videothumbnail");

    public final GuiImage thumbnail = new GuiImage().setSize(200, 112).setTexture(Utils.DEFAULT_THUMBNAIL);

    public final GuiButton uploadButton = new GuiButton(this).setSize(98, 20);

    public final GuiButton closeButton = new GuiButton(this).onClick(new Runnable() {
        @Override
        public void run() {
            previousScreen.display();
        }
    }).setSize(98, 20).setI18nLabel("replaymod.gui.back");

    public final GuiPanel rightPanel = new GuiPanel(this)
            .addElements(null, visibilityDropdown, thumbnailButton, thumbnail)
            .setLayout(new VerticalLayout(VerticalLayout.Alignment.TOP).setSpacing(10));

    private YoutubeUploader upload;

    {
        setLayout(new CustomLayout<GuiScreen>() {
            @Override
            protected void layout(GuiScreen container, int width, int height) {
                pos(leftPanel, 10, 10);
                size(leftPanel, width - 200 - 30, height - 20);

                pos(rightPanel, width - 210, 10);
                pos(uploadButton, width - 210, height - 30);
                pos(closeButton, width - 108, height - 30);
            }
        });

        setState(false);
        inputValidation.run();
    }

    private void setState(boolean uploading) {
        forEach(GuiElement.class, each -> each.setEnabled(!uploading));
        uploadButton.setEnabled();
        if (uploading) {
            uploadButton.onClick(() -> upload.cancel()).setI18nLabel("replaymod.gui.cancel");
        } else {
            uploadButton.onClick(() -> {
                String clientId = clientIdField.getText().trim();
                SettingsRegistry registry = ReplayMod.instance.getSettingsRegistry();
                registry.set(YoutubeUpload.CLIENT_ID, clientId);
                registry.save();

                setState(true);

                upload = new YoutubeUploader(clientId, RenderedVideo.get(videoFile.getName()), videoFrames,
                        thumbnailFormat, thumbnailImage, settings, visibilityDropdown.getSelectedValue(),
                        nameField.getText(), String.join("\n", descriptionField.getText()), tagsField.getText().split(","));
                Futures.addCallback(upload.upload(), new FutureCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        String url = "https://youtu.be/" + result;
                        EagRuntime.openLink(url);
                        upload = null;
                        progressBar.setLabel(I18n.format("replaymod.gui.ytuploadprogress.done", url));
                        setState(false);
                    }

                    @Override
                    public void onFailure(Throwable t) {
                        if (upload.isCancelled()) {
                            progressBar.setProgress(0);
                            progressBar.setLabel("%d%%");
                        } else {
                            t.printStackTrace();
                            progressBar.setProgress(0);
                            progressBar.setLabel(t.getMessage());
                        }
                        upload = null;
                        setState(false);
                    }
                });
            }).setI18nLabel("replaymod.gui.upload");
        }
    }

    private void receiveThumbnail() {
        if (getMinecraft().currentScreen != toMinecraft()) {
            return;
        }
        FileChooserResult result = EagRuntime.getFileChooserResult();
        if (result == null) {
            ReplayMod.instance.runLater(this::receiveThumbnail);
            return;
        }
        EagRuntime.clearFileChooserResult();
        thumbnailButton.setLabel(result.fileName);
        ImageData image;
        try {
            thumbnailImage = result.fileData;
            thumbnailFormat = thumbnailImage[0] == (byte) 0xFF ? "jpeg" : thumbnailImage[0] == (byte) 0x89 ? "png" : "unknown";
            image = Images.read(new ByteArrayInputStream(thumbnailImage));
        } catch (Throwable t) {
            t.printStackTrace();
            thumbnailImage = null;
            image = null;
        }
        if (image != null) {
            thumbnail.setTexture(image);
        }
        inputValidation.run();
    }

    @Override
    public void draw(GuiRenderer renderer, ReadableDimension size, RenderInfo renderInfo) {
        if (upload != null && upload.getState() != null) {
            progressBar.setProgress((float) upload.getProgress());
            progressBar.setI18nLabel("replaymod.gui.ytuploadprogress." + upload.getState().name().toLowerCase());
        }
        super.draw(renderer, size, renderInfo);
    }
}
