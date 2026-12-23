package dev.proxvoice.client;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class VoiceSettingsScreen extends Screen {
    private final Screen parent;
    private final Minecraft minecraft;
    private int nextY;

    public VoiceSettingsScreen(Screen parent) {
        super(Component.translatable("screen.proxvoice.settings"));
        this.parent = parent;
        this.minecraft = Minecraft.getInstance();
    }

    @Override
    protected void init() {
        int buttonWidth = Math.min(280, this.width - 32);
        int x = (this.width - buttonWidth) / 2;
        nextY = 45;

        addSettingButton(x, buttonWidth, "option.proxvoice.mode", this::modeLabel, () -> {
            Audio.openMic = !Audio.openMic;
            save();
        });
        addSettingButton(x, buttonWidth, "option.proxvoice.effect", this::effectLabel, () -> {
            Audio.effect = (Audio.effect + 1) % Audio.EFFECTS.length;
            save();
        });
        addSettingButton(x, buttonWidth, "option.proxvoice.pitch", this::pitchLabel, () -> {
            Audio.pitchPercent = Audio.pitchPercent >= 200 ? 50 : Audio.pitchPercent + 25;
            save();
        });
        addSettingButton(x, buttonWidth, "option.proxvoice.sensitivity", this::sensitivityLabel, () -> {
            Audio.micSensitivityPercent = Audio.micSensitivityPercent >= 200
                    ? 50 : Audio.micSensitivityPercent + 25;
            save();
        });
        addSettingButton(x, buttonWidth, "option.proxvoice.volume", this::volumeLabel, () -> {
            Audio.voiceVolumePercent = Audio.voiceVolumePercent >= 200
                    ? 0 : Audio.voiceVolumePercent + 25;
            save();
        });
        addSettingButton(x, buttonWidth, "option.proxvoice.mute", this::muteLabel, () -> {
            Audio.muted = !Audio.muted;
            save();
        });
        addSettingButton(x, buttonWidth, "option.proxvoice.indicator", this::indicatorLabel, () -> {
            Audio.showIndicator = !Audio.showIndicator;
            save();
        });

        addRenderableWidget(Button.builder(Component.translatable("gui.done"),
                        button -> minecraft.gui.setScreen(parent))
                .bounds(x, nextY + 4, buttonWidth, 20).build());
    }

    private void addSettingButton(int x, int width, String key, Supplier<Component> label, Runnable change) {
        addRenderableWidget(Button.builder(label.get(), button -> {
                    change.run();
                    button.setMessage(label.get());
                })
                .bounds(x, nextY, width, 20).build());
        nextY += 24;
    }

    private Component modeLabel() {
        return Component.translatable("option.proxvoice.mode",
                Component.translatable(Audio.openMic ? "value.proxvoice.open_mic" : "value.proxvoice.push_to_talk"));
    }

    private Component effectLabel() {
        return Component.translatable("option.proxvoice.effect", Component.literal(Audio.EFFECTS[Audio.effect]));
    }

    private Component pitchLabel() {
        return Component.translatable("option.proxvoice.pitch", Audio.pitchPercent);
    }

    private Component sensitivityLabel() {
        return Component.translatable("option.proxvoice.sensitivity", Audio.micSensitivityPercent);
    }

    private Component volumeLabel() {
        return Component.translatable("option.proxvoice.volume", Audio.voiceVolumePercent);
    }

    private Component muteLabel() {
        return Component.translatable("option.proxvoice.mute",
                Component.translatable(Audio.muted ? "value.proxvoice.off" : "value.proxvoice.on"));
    }

    private Component indicatorLabel() {
        return Component.translatable("option.proxvoice.indicator",
                Component.translatable(Audio.showIndicator ? "value.proxvoice.on" : "value.proxvoice.off"));
    }

    private void save() {
        VoiceSettings.save(minecraft.gameDirectory.toPath());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        extractBackground(graphics, mouseX, mouseY, partialTick);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title, width / 2, 25, 0xFFFFFF);
    }
}
