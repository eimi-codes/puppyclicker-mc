package ie.eim.puppyclicker.client;

import ie.eim.puppyclicker.api.PuppyClickerApi;
import ie.eim.puppyclicker.api.PuppyClickerApi.OscActionCapabilities;
import ie.eim.puppyclicker.api.PuppyClickerApi.ValidationResult;
import ie.eim.puppyclicker.config.PuppyClickerConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineLabel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/**
 * Client-side connection and credential editor.
 *
 * <p>The draft remains unsaved until {@code GET /me} accepts it and device capabilities are
 * checked. The field is masked by default,
 * and its narration deliberately omits the value so screen readers cannot announce a secret.</p>
 */
public final class PuppyClickerConfigScreen extends Screen {
    private static final int CONTENT_WIDTH = 360;
    private static final int FIELD_HEIGHT = 20;

    private final Screen parent;
    private String draftApiKey;
    private Component status;
    private MaskedEditBox apiKeyField;
    private Button visibilityButton;
    private Button validateButton;
    private Button clearButton;
    private Button getKeyButton;
    private Button automationsButton;
    private boolean masked = true;
    private boolean validating;

    public PuppyClickerConfigScreen(Screen parent) {
        super(new TranslatableComponent("screen.puppyclicker.config.title"));
        this.parent = parent;
        this.draftApiKey = PuppyClickerConfig.apiKey();
        this.status = draftApiKey.isBlank()
                ? new TranslatableComponent("screen.puppyclicker.config.status.enter_key")
                : new TranslatableComponent("screen.puppyclicker.config.status.stored");
    }

    @Override
    protected void init() {
        int contentWidth = Math.min(CONTENT_WIDTH, this.width - 32);
        int left = (this.width - contentWidth) / 2;
        int visibilityWidth = 72;

        apiKeyField = new MaskedEditBox(
                this.font,
                left,
                49,
                contentWidth - visibilityWidth - 6,
                FIELD_HEIGHT,
                new TranslatableComponent("screen.puppyclicker.config.api_key"));
        apiKeyField.setMaxLength(256);
        apiKeyField.setValue(draftApiKey);
        apiKeyField.setResponder(value -> {
            draftApiKey = value;
            updateValidateButton();
        });
        applyMaskFormatter();
        this.addRenderableWidget(apiKeyField);

        visibilityButton = this.addRenderableWidget(new Button(
                left + contentWidth - visibilityWidth, 49, visibilityWidth, FIELD_HEIGHT,
                visibilityLabel(), button -> toggleVisibility()));

        validateButton = this.addRenderableWidget(new Button(
                this.width / 2 - 120, 122, 240, 20,
                new TranslatableComponent("screen.puppyclicker.config.validate_save"),
                button -> validateAndSave()));

        getKeyButton = this.addRenderableWidget(new Button(
                this.width / 2 - 120, 148, 118, 20,
                new TranslatableComponent("screen.puppyclicker.config.get_key"),
                button -> showApiKeyHelp()));

        automationsButton = this.addRenderableWidget(new Button(
                this.width / 2 + 2, 148, 118, 20,
                new TranslatableComponent("screen.puppyclicker.config.automations_short"),
                button -> {
                    if (this.minecraft != null) {
                        this.minecraft.setScreen(new AutomationConfigScreen(this));
                    }
                }));

        clearButton = this.addRenderableWidget(new Button(
                this.width / 2 - 120, 174, 118, 20,
                new TranslatableComponent("screen.puppyclicker.config.clear"),
                button -> clearSavedKey()));

        this.addRenderableWidget(new Button(
                this.width / 2 + 2, 174, 118, 20,
                new TranslatableComponent("gui.done"), button -> onClose()));

        updateValidateButton();
        this.setInitialFocus(apiKeyField);
    }

    private void toggleVisibility() {
        masked = !masked;
        applyMaskFormatter();
        visibilityButton.setMessage(visibilityLabel());
    }

    private void showApiKeyHelp() {
        status = new TranslatableComponent("screen.puppyclicker.config.status.key_help");
        narrateStatus();
    }

    private Component visibilityLabel() {
        return new TranslatableComponent(masked
                ? "screen.puppyclicker.config.show"
                : "screen.puppyclicker.config.hide");
    }

    private void applyMaskFormatter() {
        if (apiKeyField == null) {
            return;
        }
        // Formatter changes presentation only; getValue still returns the real draft for saving.
        apiKeyField.setFormatter(masked
                ? (value, offset) -> FormattedCharSequence.forward(
                        "•".repeat(value.length()), Style.EMPTY)
                : (value, offset) -> FormattedCharSequence.forward(value, Style.EMPTY));
    }

    private void updateValidateButton() {
        if (validateButton != null) {
            validateButton.active = !validating && !draftApiKey.trim().isEmpty();
        }
        if (apiKeyField != null) {
            apiKeyField.setEditable(!validating);
        }
        if (visibilityButton != null) {
            visibilityButton.active = !validating;
        }
        if (clearButton != null) {
            clearButton.active = !validating && !PuppyClickerConfig.apiKey().isBlank();
        }
        if (getKeyButton != null) {
            getKeyButton.active = !validating;
        }
        if (automationsButton != null) {
            automationsButton.active = !validating;
        }
    }

    private void clearSavedKey() {
        if (!masked) {
            toggleVisibility();
        }
        PuppyClickerConfig.clearApiKey();
        draftApiKey = "";
        apiKeyField.setValue("");
        status = new TranslatableComponent("screen.puppyclicker.config.status.cleared")
                .withStyle(ChatFormatting.GREEN);
        updateValidateButton();
        narrateStatus();
    }

    private void validateAndSave() {
        if (this.minecraft == null || validating) {
            return;
        }

        String candidate = draftApiKey.trim();
        if (!candidate.startsWith("pak_")) {
            status = new TranslatableComponent("message.puppyclicker.invalid_api_key_format")
                    .withStyle(ChatFormatting.RED);
            narrateStatus();
            return;
        }

        if (!masked) {
            toggleVisibility();
        }
        validating = true;
        status = new TranslatableComponent("screen.puppyclicker.config.status.validating");
        updateValidateButton();
        narrateStatus();

        PuppyClickerApi.validateApiKey(candidate).whenComplete((result, throwable) ->
                // Validation completes on an HTTP worker; return before touching Screen state.
                this.minecraft.execute(() -> {
                    if (this.minecraft.screen != this) {
                        return;
                    }
                    validating = false;
                    if (throwable != null) {
                        status = new TranslatableComponent("message.puppyclicker.network_error")
                                .withStyle(ChatFormatting.RED);
                    } else {
                        applyValidationResult(candidate, result);
                    }
                    updateValidateButton();
                    narrateStatus();
                }));
    }

    private void applyValidationResult(String candidate, ValidationResult result) {
        status = switch (result.outcome()) {
            case SUCCESS -> {
                OscActionCapabilities capabilities = result.oscCapabilities();
                PuppyClickerConfig.saveValidatedApiKey(candidate, result.accountId(), capabilities);
                draftApiKey = candidate;
                yield new TranslatableComponent(
                                capabilities.available()
                                        ? "screen.puppyclicker.config.status.saved_with_osc"
                                        : "screen.puppyclicker.config.status.saved_no_osc",
                                capabilities.maxIntensity(),
                                capabilities.maxDurationMillis())
                        .withStyle(ChatFormatting.GREEN);
            }
            case INVALID_REQUEST -> new TranslatableComponent("message.puppyclicker.invalid_api_key_format")
                    .withStyle(ChatFormatting.RED);
            case RATE_LIMITED -> result.retryAfter().isBlank()
                    ? new TranslatableComponent("message.puppyclicker.rate_limited")
                            .withStyle(ChatFormatting.RED)
                    : new TranslatableComponent("message.puppyclicker.rate_limited_retry", result.retryAfter())
                            .withStyle(ChatFormatting.RED);
            case HTTP_ERROR -> result.statusCode() == 401 || result.statusCode() == 403
                    ? new TranslatableComponent(
                                    "screen.puppyclicker.config.status.rejected",
                                    result.statusCode())
                            .withStyle(ChatFormatting.RED)
                    : new TranslatableComponent("message.puppyclicker.http_error", result.statusCode())
                            .withStyle(ChatFormatting.RED);
            case TIMEOUT -> new TranslatableComponent("message.puppyclicker.timeout")
                    .withStyle(ChatFormatting.RED);
            case NETWORK_UNAVAILABLE -> new TranslatableComponent("message.puppyclicker.network_unavailable")
                    .withStyle(ChatFormatting.RED);
            case INVALID_RESPONSE -> new TranslatableComponent("message.puppyclicker.invalid_response")
                    .withStyle(ChatFormatting.RED);
            case NETWORK_ERROR -> new TranslatableComponent("message.puppyclicker.network_error")
                    .withStyle(ChatFormatting.RED);
        };
    }

    private void narrateStatus() {
        this.triggerImmediateNarration(true);
    }

    @Override
    public Component getNarrationMessage() {
        return new TextComponent("").append(this.title).append(". ").append(this.status);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(parent);
        }
    }

    @Override
    public void render(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
        // Screen.render owns the background pass. Render it and the widgets first so the
        // background blur cannot be applied over labels drawn by this screen.
        super.render(poseStack, mouseX, mouseY, partialTick);
        int contentWidth = Math.min(CONTENT_WIDTH, this.width - 32);
        int left = (this.width - contentWidth) / 2;
        drawCenteredString(poseStack, this.font, this.title, this.width / 2, 14, 0xFFFFFF);
        drawString(
                poseStack, this.font,
                new TranslatableComponent("screen.puppyclicker.config.api_key"),
                left,
                36,
                0xC0C0C0);
        MultiLineLabel.create(this.font, this.status, contentWidth)
                .renderCentered(poseStack, this.width / 2, 77, 9, 0xFFFFFF);
        MultiLineLabel.create(
                        this.font,
                        new TranslatableComponent("screen.puppyclicker.config.privacy"),
                        contentWidth)
                .renderCentered(poseStack, this.width / 2, 202, 9, 0xC0C0C0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static final class MaskedEditBox extends EditBox {
        private MaskedEditBox(
                Font font,
                int x,
                int y,
                int width,
                int height,
                Component message) {
            super(font, x, y, width, height, message);
        }

        @Override
        protected MutableComponent createNarrationMessage() {
            // Never include EditBox#getValue here: it is a bearer credential.
            return new TranslatableComponent("screen.puppyclicker.config.api_key_narration");
        }
    }
}
