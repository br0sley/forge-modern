package forge.screens.match.views;

import com.badlogic.gdx.graphics.Color;
import forge.Forge;
import org.apache.commons.lang3.StringUtils;

import com.badlogic.gdx.utils.Align;

import forge.Graphics;
import forge.assets.FSkinColor;
import forge.assets.FSkinColor.Colors;
import forge.assets.FSkinFont;
import forge.assets.TextRenderer;
import forge.card.CardZoom;
import forge.game.card.CardView;
import forge.menu.FMagnifyView;
import forge.toolbox.FButton;
import forge.toolbox.FButton.Corner;
import forge.toolbox.FContainer;
import forge.toolbox.FDisplayObject;
import forge.toolbox.FEvent.FEventHandler;
import forge.util.TextBounds;
import forge.util.Utils;
import com.badlogic.gdx.math.MathUtils;
import forge.localinstance.properties.ForgeConstants;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.model.FModel;
import forge.screens.match.MatchController;
import forge.gamemodes.match.YieldController;
import forge.toolbox.FEvent;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import forge.assets.FImage;
import forge.assets.FTextureRegionImage;

public class VPrompt extends FContainer {
    public static final float HEIGHT = Utils.AVG_FINGER_HEIGHT;
    public static final float BTN_WIDTH = HEIGHT * 1.95f;
    public static final float PADDING = Utils.scale(2);
    private static final Color COMPACT_SCRIM = new Color(30 / 255f, 35 / 255f, 40 / 255f, 0.62f);
    private static final Color MENU_BTN_ON = new Color(1f, 1f, 1f, 0.28f);
    private static final Color MENU_BTN_OFF = new Color(1f, 1f, 1f, 0.14f);
    private static final java.util.regex.Pattern FROSTED_BREAKS = java.util.regex.Pattern.compile("\\s*\\n+\\s*");
    private String frostedSource, frostedText; //the frosted message block is fitted once per message and size, not every frame
    private float frostedW, frostedH;
    private FSkinFont frostedFont;
    public static final FSkinFont FONT = FSkinFont.card(14);
    public static FSkinColor getBackColor() {
        if (Forge.isMobileAdventureMode)
            return FSkinColor.get(Colors.ADV_CLR_THEME2);
        return FSkinColor.get(Colors.CLR_THEME2);
    }
    public static FSkinColor getForeColor() {
        if (Forge.isMobileAdventureMode)
            return FSkinColor.get(Colors.ADV_CLR_TEXT);
        return FSkinColor.get(Colors.CLR_TEXT);
    }

    private final FButton btnOk, btnCancel;
    private final MessageLabel lblMessage;
    private String message;
    private CardView card;

    private static final float UNDO_SIZE = HEIGHT * 0.62f;
    private static final float UNDO_GAP = Utils.scale(10);
    private final UndoButton btnUndo;
    private final MenuButton btnMenu;
    private boolean menuShown;       //the compact layout hides the top menu, so this prompt carries the button that shows it
    private Runnable menuAction;
    private boolean undoShown;      //whether the undo button is currently part of the layout
    private boolean undoRequested;  //the game labelled Cancel as Undo, so there is something to undo

    private static final boolean UNDO_ICON_MIRRORED = false; //flip this if the arrow points the wrong way
    private static TextureAtlas undoAtlas;
    private static FImage undoIcon;

    private static FImage getUndoIcon() {
        TextureAtlas atlas = null;
        try {
            atlas = Forge.getAssets().getTransformAtlas(); //kept by the asset manager, so a reloaded atlas is noticed
        } catch (Exception ignored) { }
        if (atlas != undoAtlas) { //first use, or the atlas was reloaded
            undoAtlas = atlas;
            undoIcon = null;
            TextureRegion region = atlas == null ? null : atlas.findRegion("rotate");
            if (region != null) {
                if (UNDO_ICON_MIRRORED) {
                    region = new TextureRegion(region);
                    region.flip(true, false);
                }
                undoIcon = new FTextureRegionImage(region);
            }
        }
        return undoIcon;
    }

    private boolean overMatch; //the match screen's own prompts float over the background in the compact layout, a dialog's prompt does not

    public void setOverMatch(boolean value) { overMatch = value; }

    /** @return true while the match screen is showing in the compact layout, so its prompts and dialogs use the frosted look */
    public static boolean isFrostedMatch() {
        return VPlayerPanel.isFrosted() && Forge.getCurrentScreen() instanceof forge.screens.match.MatchScreen;
    }

    public static final Color GLASS_SOLID = new Color(30 / 255f, 35 / 255f, 40 / 255f, 0.95f);
    public static final Color GLASS_EDGE = new Color(1f, 1f, 1f, 0.14f);

    /** Shows or hides the round menu button beside the OK button; pressing it runs the action. */
    public void setMenuButton(boolean shown, Runnable action) {
        menuAction = action;
        if (menuShown != shown) {
            menuShown = shown;
            revalidate();
        }
    }

    private class MenuButton extends FDisplayObject {
        boolean pressed;

        @Override
        public boolean press(float x, float y) { pressed = true; return true; }

        @Override
        public boolean release(float x, float y) {
            if (pressed) { pressed = false; return true; }
            return false;
        }

        @Override
        public boolean tap(float x, float y, int count) {
            if (menuAction != null) { menuAction.run(); }
            return true;
        }

        @Override
        public void draw(Graphics g) {
            final float cx = getWidth() / 2, cy = getHeight() / 2;
            final float r = Math.min(getWidth(), getHeight()) / 2f * 0.9f;
            g.fillCircle(pressed || isHovered() ? MENU_BTN_ON : MENU_BTN_OFF, cx, cy, r);
            g.drawCircle(Utils.scale(1), GLASS_EDGE, cx, cy, r);
            final float lineW = r * 1.0f, lineH = Math.max(1.5f, r * 0.14f), gap = r * 0.36f;
            final Color c = Color.WHITE;
            for (int i = -1; i <= 1; i++) { //three bars
                g.fillRect(c, cx - lineW / 2, cy + i * gap - lineH / 2, lineW, lineH);
            }
        }
    }

    public void setCardView(final CardView card) {
        this.card = card;
    }

    public VPrompt(String okText, String cancelText, FEventHandler okCommand, FEventHandler cancelCommand) {
        lblMessage = add(new MessageLabel());
        lblMessage.setLeft(BTN_WIDTH);
        lblMessage.setHeight(HEIGHT);
        btnOk = add(new PrimaryButton(okText, okCommand));
        btnCancel = add(new CancelButton(cancelText, e -> onCancelPressed(cancelCommand, e)));
        btnUndo = add(new UndoButton());
        btnMenu = add(new MenuButton());
        btnMenu.setVisible(false);
        btnOk.setSize(BTN_WIDTH, HEIGHT);
        btnCancel.setSize(BTN_WIDTH, HEIGHT);
        btnOk.setCorner(Corner.BottomLeft);
        btnCancel.setCorner(Corner.BottomRight);
        btnOk.setEnabled(false); //disable buttons until first input queued
        btnCancel.setEnabled(false);
    }

    public FButton getBtnOk() {
        return btnOk;
    }

    public FButton getBtnCancel() {
        return btnCancel;
    }

    public String getMessage() {
        return message;
    }
    private boolean floating;
    public boolean isFloating() { return floating; }
    public void setFloating(boolean value) {
        if (floating != value) {
            floating = value;
            revalidate();
        }
    }
    private boolean beforeCombat() {
        var game = MatchController.instance.getGameView();
        return game != null && game.getPhase() != null && "MAIN1".equals(game.getPhase().name())
                && game.getPlayerTurn() != null && game.getPlayerTurn().equals(MatchController.instance.getCurrentPlayer());
    }
    private String priorityHint;
    private boolean responding;
    private boolean summoning;
    private CombatGuide.Choice combatChoice;

    // Keep the complete engine message for inspection. Only condense ordinary English priority
    // prompts when the turn and phase are already visible in the header.
    private String priorityHint(String text) {
        if (!overMatch || Forge.isMobileAdventureMode || (Forge.isLandscapeMode() && !VPlayerPanel.isUnifiedPhase())
                || text == null || !text.startsWith("Priority: ")) { return null; }
        String[] lines = text.split("\n");
        if (lines.length != 4 || !lines[1].startsWith("Turn: ") || !lines[1].endsWith(")")
                || !lines[2].startsWith("Phase: ")) { return null; }
        String actor = lines[0].substring(10);
        var player = MatchController.instance.getCurrentPlayer();
        var game = MatchController.instance.getGameView();
        if (player == null || game == null || game.getPhase() == null || !actor.equals(player.getName())
                || !lines[2].substring(7).equals(game.getPhase().nameForUi)) { return null; }
        if (!"Stack: Empty".equals(lines[3])) {
            if (!lines[3].matches("Stack: [1-9][0-9]* to Resolve[.]")) { return null; }
            responding = true;
            var item = game.peekStack();
            if (item == null) { return "Respond now or pass."; }
            var source = item.getSourceCard();
            String name = source == null ? null : source.getName();
            boolean ability = item.isAbility() || item.isTrigger();
            if (!ability && player.equals(item.getActivatingPlayer()) && source != null
                    && source.getCurrentState().isCreature()) {
                summoning = true;
                String creature = StringUtils.isBlank(name) || name.length() > 32 ? "your creature" : name;
                return "Summoning " + creature + "… Play an instant, use an ability or continue.";
            }
            if (StringUtils.isBlank(name) || name.length() > 32) {
                return ability ? "An ability is pending. Respond now or pass."
                        : "A spell is pending. Respond now or pass.";
            }
            if (ability) { return name + "’s ability is next. Respond now or pass."; }
            var caster = item.getActivatingPlayer();
            if (caster == null) { return name + " is next. Respond now or pass."; }
            return (player.equals(caster) ? "You" : caster.getName()) + " cast " + name + ". Respond now or pass.";
        }
        boolean ownTurn = player.equals(game.getPlayerTurn());
        var combat = game.getCombat();
        String hint = CombatGuide.priority(game.getPhase().name(), ownTurn, combat == null ? -1 : combat.getNumAttackers());
        if (!Forge.isLandscapeMode() && !VPlayerPanel.isUnifiedPhase() && game.getPlayerTurn() != null) {
            String who = ownTurn ? "Your turn" : game.getPlayerTurn().getName() + "’s turn";
            return who + " · " + VUnifiedPhase.getPhaseName(game.getPhase()) + "\n" + hint;
        }
        return hint;
    }

    public void setMessage(String message0) {
        setMessage(message0, null);
    }
    public void setMessage(String message0, CardView card0) {
        message = message0;
        card = card0;
        responding = false;
        summoning = false;
        priorityHint = card0 == null ? priorityHint(message0) : null;
        combatChoice = card0 == null && overMatch && !Forge.isMobileAdventureMode
                ? CombatGuide.choice(message0) : null;
    }

    private boolean showPriorityHint() {
        return priorityHint != null && btnOk.isEnabled() && "OK".equals(btnOk.getText())
                && (!Forge.isLandscapeMode() || VPlayerPanel.isUnifiedPhase());
    }

    private boolean showCombatChoice() {
        return combatChoice != null && btnOk.isEnabled() && "OK".equals(btnOk.getText())
                && (!combatChoice.attacking() || "Alpha Strike".equals(btnCancel.getText())
                        || "Call Back".equals(btnCancel.getText()));
    }

    /** Flashes animation on input panel if play is currently waiting on input. */
    public void remind() {
        //SDisplayUtil.remind(view);
    }

    /** Small round undo button that sits beside the End Turn button. */
    private class UndoButton extends FDisplayObject {
        boolean pressed;
        @Override
        public boolean press(float x, float y) {
            if (isVisible() && isEnabled()) {
                pressed = true;
                return true;
            }
            return false;
        }

        @Override
        public boolean release(float x, float y) {
            if (pressed) {
                pressed = false;
                return true;
            }
            return false;
        }

        @Override
        public boolean tap(float x, float y, int count) {
            MatchController.instance.getGameController().undoLastAction();
            return true;
        }

        @Override
        public void draw(Graphics g) {
            float cx = getWidth() / 2, cy = getHeight() / 2;
            FImage icon = getUndoIcon();
            if (icon != null) { //round art from the zoom atlas: dim at rest, bright on hover, blue tint while pressed
                float d = Math.min(getWidth(), getHeight()) * (isHovered() || pressed ? 1f : 0.9f);
                Batch b = g.getBatch();
                float oldColor = b.getPackedColor();
                float a = g.getfloatAlphaComposite();
                if (pressed) {
                    b.setColor(0.45f, 0.7f, 1f, a);
                } else {
                    b.setColor(1f, 1f, 1f, a * (isHovered() ? 1f : 0.75f));
                }
                g.drawImage(icon, cx - d / 2, cy - d / 2, d, d);
                b.setPackedColor(oldColor);
                return;
            }
            float r = Math.min(getWidth(), getHeight()) / 2f * (isHovered() ? 1f : 0.9f);
            boolean adv = Forge.isMobileAdventureMode;
            FSkinColor fill = FSkinColor.get(isHovered() && !pressed
                ? (adv ? Colors.ADV_CLR_PHASE_INACTIVE_ENABLED : Colors.CLR_PHASE_INACTIVE_ENABLED)
                : isHovered() && pressed ? (adv ? Colors.ADV_CLR_PHASE_ACTIVE_ENABLED : Colors.CLR_PHASE_ACTIVE_ENABLED)
                : (adv ? Colors.ADV_CLR_INACTIVE : Colors.CLR_INACTIVE));
            FSkinColor fore = getForeColor();
            float line = Utils.scale(1.5f);
            g.fillCircle(fill, cx, cy, r);
            g.drawCircle(Utils.scale(1), fore, cx, cy, r);

            //counter-clockwise arc with an arrowhead
            float ar = r * 0.45f, start = 25f, end = 255f;
            int steps = 14;
            float px = cx + ar * MathUtils.cosDeg(start), py = cy - ar * MathUtils.sinDeg(start);
            for (int i = 1; i <= steps; i++) {
                float a = start + (end - start) * i / steps;
                float nx = cx + ar * MathUtils.cosDeg(a), ny = cy - ar * MathUtils.sinDeg(a);
                g.drawLine(line, fore, px, py, nx, ny);
                px = nx;
                py = ny;
            }
            float dx = -MathUtils.sinDeg(end), dy = -MathUtils.cosDeg(end); //direction of travel on screen
            float head = r * 0.38f;
            drawHead(g, fore, line, px, py, dx, dy, head, 150f);
            drawHead(g, fore, line, px, py, dx, dy, head, -150f);
        }

        private void drawHead(Graphics g, FSkinColor c, float line, float px, float py, float dx, float dy, float len, float deg) {
            float rx = dx * MathUtils.cosDeg(deg) - dy * MathUtils.sinDeg(deg);
            float ry = dx * MathUtils.sinDeg(deg) + dy * MathUtils.cosDeg(deg);
            g.drawLine(line, c, px, py, px + rx * len, py + ry * len);
        }
    }

    private static int separateUndoCache = -1;

    /** @return true if undo has its own round button and Cancel stays End Turn (otherwise the old look is kept) */
    public static boolean isSeparateUndo() {
        if (separateUndoCache < 0) { reloadSeparateUndo(); }
        return separateUndoCache == 1;
    }

    /** Call when the setting changes. */
    public static void reloadSeparateUndo() {
        separateUndoCache = FModel.getPreferences().getPrefBoolean(FPref.UI_SEPARATE_UNDO_BUTTON) ? 1 : 0;
    }

    /** Sets whether the current Cancel button represents an available undo action. */
    public void setUndoAvailable(boolean available) {
        boolean requested = available
                && !ForgeConstants.UNDO_MODE_OFF.equals(
                        FModel.getPreferences().getPref(FPref.UI_UNDO_MODE));
        boolean showUndo = requested && isSeparateUndo();

        if (undoRequested == requested && undoShown == showUndo) {
            return;
        }

        undoRequested = requested;
        undoShown = showUndo;
        revalidate();
    }

    /**
     * The Cancel button. While an undo is possible the game labels it "Undo (n)"; with the separate undo button that
     * turns into the round undo button and Cancel stays End Turn.
     */
    private class PrimaryButton extends FButton {
        PrimaryButton(String text, FEventHandler command) { super(text, command); }
        @Override public void draw(Graphics g) {
            if (!overMatch || Forge.isMobileAdventureMode) { super.draw(g); return; }
            drawModernAction(g, this, true);
        }
    }

    private static final Color ACTION_DISABLED = new Color(0.16f, 0.20f, 0.26f, 1f);
    private static final Color OWN_BUBBLE = new Color(0.025f, 0.24f, 0.26f, 0.98f);
    private static final Color OWN_EDGE = new Color(0.18f, 0.85f, 0.78f, 1f);
    private static final Color RIVAL_BUBBLE = new Color(0.36f, 0.075f, 0.10f, 0.98f);
    private static final Color RIVAL_EDGE = new Color(1f, 0.42f, 0.35f, 1f);

    // Priority changes during combat. The active player remains the attacking side.
    private Boolean ownTurn() {
        var game = MatchController.instance.getGameView();
        var player = MatchController.instance.getCurrentPlayer();
        if (game == null || player == null || game.getPlayerTurn() == null) { return null; }
        return player.equals(game.getPlayerTurn());
    }

    private static final Color ACTION_PRIMARY = new Color(0.10f, 0.43f, 0.48f, 1f);
    private static final Color ACTION_SECONDARY = new Color(0.23f, 0.29f, 0.37f, 1f);
    private static final Color ACTION_EDGE = new Color(0.96f, 0.76f, 0.40f, 1f);

    private void drawModernAction(Graphics g, FButton button, boolean primary) {
        float w = button.getWidth(), h = button.getHeight(), inset = Utils.scale(4);
        // The engine owns the label, enabled state and command; emphasize only an available action.
        boolean emphasized = button.isEnabled() && (primary || !btnOk.isEnabled());
        Color fill = !button.isEnabled() ? ACTION_DISABLED : emphasized ? ACTION_PRIMARY : ACTION_SECONDARY;
        if (button.isHovered() && button.isEnabled()) fill = fill.cpy().lerp(Color.WHITE, 0.15f);
        if (w <= 4 * inset || h <= 2 * inset) { return; }
        float bevel = inset * 0.55f;
        float radius = h * 0.24f;
        g.fillRoundRect(Color.BLACK, inset, inset + bevel, w - 2 * inset, h - 2 * inset, radius);
        g.fillRoundRect(emphasized ? ACTION_EDGE : ACTION_SECONDARY, inset, inset,
                w - 2 * inset, h - 2 * inset, radius);
        float inner = inset + bevel;
        g.fillRoundRect(fill, inner, inner, w - 2 * inner, h - 2 * inner, radius - bevel);
        String label = primary && showPriorityHint() ? (summoning ? "Continue" : "Pass") : button.getText();
        if (floating && primary && showPriorityHint() && !responding && beforeCombat()) { label = "To combat"; }
        if (showCombatChoice()) {
            label = combatChoice.label(primary, btnCancel.getText(), label);
        }
        if (!StringUtils.isEmpty(label)) {
            g.drawText(label, FSkinFont.card(16), button.isEnabled() ? Color.WHITE : Color.LIGHT_GRAY,
                    inset * 2, inset, w - 4 * inset, h - 2 * inset, false, Align.center, true);
        }
    }

    private class CancelButton extends FButton {
        @Override public void draw(Graphics g) {
            if (!overMatch || Forge.isMobileAdventureMode) { super.draw(g); return; }
            drawModernAction(g, this, false);
        }
        private CancelButton(String text, FEventHandler command) {
            super(text, command);
        }

        private static String msg(String key) {
            try {
                return Forge.getLocalizer().getMessage(key);
            } catch (NullPointerException e) { // localizer not ready (startup / teardown)
                return null;
            }
        }

        @Override
        public void setText(String text0) {
            if (undoRequested && isSeparateUndo()
                    && !ForgeConstants.UNDO_MODE_OFF.equals(FModel.getPreferences().getPref(FPref.UI_UNDO_MODE))) {
                String endTurn = msg("lblEndTurn");
                if (endTurn != null) {
                    text0 = endTurn;
                }
            }
            super.setText(text0);
        }
    }

    private void onCancelPressed(FEventHandler command, FEvent e) {
        if (undoRequested && isSeparateUndo()) {
            // With a separate Undo button, Cancel has been repurposed as End Turn.
            YieldController.endTurn(MatchController.instance.getGameController(), MatchController.instance.getCurrentPlayer());
        } else if (undoRequested) {
            // Without a separate Undo button, Cancel itself performs Undo.
            MatchController.instance.getGameController().undoLastAction();
        } else if (command != null) {
            command.handleEvent(e);
        }
    }

    @Override
    protected void doLayout(float width, float height) {
        boolean showUndo = undoShown;
        btnUndo.setVisible(showUndo);
        float undoSpace = showUndo ? UNDO_SIZE + 2 * UNDO_GAP : 0;

        if (floating) {
            btnMenu.setVisible(menuShown);
            float extra = menuShown ? UNDO_SIZE + 2 * UNDO_GAP : 0;
            float w = Math.max(1, (width - undoSpace - extra) / 2);
            float y = height - HEIGHT;
            lblMessage.setBounds(0, 0, width, y);
            btnMenu.setBounds(UNDO_GAP, y + (HEIGHT - UNDO_SIZE)/2, UNDO_SIZE, UNDO_SIZE);
            btnUndo.setBounds(extra + UNDO_GAP, y + (HEIGHT - UNDO_SIZE)/2, UNDO_SIZE, UNDO_SIZE);
            btnOk.setBounds(width - (Forge.reversedPrompt ? 2 : 1) * w, y, w, HEIGHT);
            btnCancel.setBounds(width - (Forge.reversedPrompt ? 1 : 2) * w, y, w, HEIGHT);
            return;
        }
        // In portrait, reserve a full line pair for guidance above the touch controls.
        if (overMatch && !Forge.isLandscapeMode() && height > HEIGHT * 1.5f) {
            float top = height - HEIGHT;
            btnMenu.setVisible(menuShown);
            float extras = undoSpace + (menuShown ? UNDO_SIZE + 2 * UNDO_GAP : 0);
            float actionW = Math.max(1f, (width - extras) / 2);
            lblMessage.setBounds(0, 0, width, top);
            btnOk.setBounds(Forge.reversedPrompt ? width - actionW : 0, top, actionW, HEIGHT);
            btnCancel.setBounds(Forge.reversedPrompt ? 0 : width - actionW, top, actionW, HEIGHT);
            float centerY = top + (HEIGHT - UNDO_SIZE) / 2;
            btnMenu.setBounds(actionW + UNDO_GAP, centerY, UNDO_SIZE, UNDO_SIZE);
            btnUndo.setBounds(width - actionW - UNDO_GAP - UNDO_SIZE, centerY, UNDO_SIZE, UNDO_SIZE);
            return;
        }
        btnOk.setBounds(0, 0, BTN_WIDTH, HEIGHT);
        btnCancel.setBounds(0, 0, BTN_WIDTH, HEIGHT);
        lblMessage.setBounds(0, 0, width, HEIGHT);
        float labelLeft = BTN_WIDTH;
        float undoX;
        if (Forge.reversedPrompt) { //End Turn on the left
            btnOk.setCorner(Corner.BottomRight);
            btnCancel.setCorner(Corner.BottomLeft);
            btnCancel.setLeft(0);
            btnOk.setLeft(width - BTN_WIDTH);
            undoX = BTN_WIDTH + UNDO_GAP;
            labelLeft = BTN_WIDTH + undoSpace;
        } else { //End Turn on the right
            btnOk.setCorner(Corner.BottomLeft);
            btnCancel.setCorner(Corner.BottomRight);
            btnOk.setLeft(0);
            btnCancel.setLeft(width - BTN_WIDTH);
            undoX = width - BTN_WIDTH - UNDO_GAP - UNDO_SIZE;
        }
        final boolean showMenu = menuShown;
        btnMenu.setVisible(showMenu);
        final float menuSpace = showMenu ? UNDO_SIZE + 2 * UNDO_GAP : 0;
        float menuX;
        if (Forge.reversedPrompt) { menuX = width - BTN_WIDTH - UNDO_GAP - UNDO_SIZE; }
        else { menuX = BTN_WIDTH + UNDO_GAP; labelLeft += menuSpace; }
        btnMenu.setBounds(menuX, (height - UNDO_SIZE) / 2, UNDO_SIZE, UNDO_SIZE);
        lblMessage.setLeft(labelLeft);
        lblMessage.setWidth(Math.max(0f, width - 2 * BTN_WIDTH - undoSpace - menuSpace));
        btnUndo.setBounds(undoX, (height - UNDO_SIZE) / 2, UNDO_SIZE, UNDO_SIZE);
    }

    @Override
    protected void drawBackground(Graphics g) {
        if (floating) {
            if (!StringUtils.isEmpty(message)) {
                float h = lblMessage.getHeight(), w = getWidth(), r = h * 0.24f;
                boolean rival = Boolean.FALSE.equals(ownTurn());
                Color bubble = rival ? RIVAL_BUBBLE : OWN_BUBBLE;
                g.fillRoundRect(rival ? RIVAL_EDGE : OWN_EDGE, 0, 0, w, h, r);
                g.fillRoundRect(bubble, PADDING, PADDING, w-2*PADDING, h-2*PADDING, r);
                float tip = w * (Forge.reversedPrompt ? 0.25f : 0.75f);
                g.fillTriangle(bubble, tip-r,h-PADDING*2, tip+r,h-PADDING*2, tip,h+r*0.55f);
            }
            return;
        }
        if (overMatch && !Forge.isMobileAdventureMode) {
            g.fillRect(new Color(0.07f, 0.10f, 0.15f, 0.98f), 0, 0, getWidth(), getHeight());
            g.fillRect(new Color(0.25f, 0.38f, 0.45f, 1f), 0, 0, getWidth(), Utils.scale(1));
            return;
        }
        if (isFrostedMatch()) {
            //the match's own prompt lets the background show through, a dialog's prompt must hide what is behind it
            g.fillRect(overMatch ? COMPACT_SCRIM : GLASS_SOLID, 0, 0, getWidth(), getHeight());
            return;
        }
        g.fillRect(getBackColor(), 0, 0, getWidth(), getHeight());
    }
    
    private class MessageLabel extends FDisplayObject {
        private final TextRenderer renderer = new TextRenderer();

        @Override
        public boolean tap(float x, float y, int count) {
            //if not enough room for prompt at given size, show magnify view
            if (StringUtils.isEmpty(message)) { return false; }
            float maxWidth = getWidth() - 2 * PADDING;
            float maxHeight = getHeight() - 2 * PADDING;
            TextBounds textBounds = renderer.getWrappedBounds(message, FONT, maxWidth);
            if (floating || showPriorityHint() || showCombatChoice() || textBounds.height > maxHeight) {
                FMagnifyView.show(this, message, getForeColor(), getBackColor(), FONT, false);
            }
            return true;
        }

        @Override
        public boolean fling(float x, float y) {
            if (card != null) {
                CardZoom.show(card);
            }
            return true;
        }

        @Override
        public boolean longPress(float x, float y) {
            if (card != null) {
                CardZoom.show(card);
            }
            return true;
        }

        @Override
        public void draw(Graphics g) {
            if (!StringUtils.isEmpty(message)) {
                float x = PADDING;
                float y = PADDING;
                float w = getWidth() - 2 * PADDING;
                float h = getHeight() - 2 * PADDING;
                if (w <= 0 || h <= 0) { return; }
                if (showPriorityHint() || showCombatChoice()) {
                    String hint = showCombatChoice() ? combatChoice.hint() : priorityHint;
                    if (floating && showPriorityHint() && !responding && beforeCombat()) { hint = "Play cards or move to combat."; }
                    if (floating && !responding) {
                        if (showCombatChoice()) {
                            hint = (combatChoice.attacking() ? "Your attack" : "Opponent attacks") + " · " + hint;
                        } else {
                            Boolean mine = ownTurn();
                            var game = MatchController.instance.getGameView();
                            if (mine != null && game != null && game.getPhase() != null) {
                                var combat = game.getCombat();
                                boolean attacking = combat != null && combat.getNumAttackers() > 0
                                        && game.getPhase().name().startsWith("COMBAT_");
                                String who = attacking ? (mine ? "You attack" : "Opponent attacks")
                                        : (mine ? "Your turn" : "Opponent’s turn");
                                hint = who + " · " + hint;
                            }
                        }
                    }
                    g.drawText(hint, floating ? FSkinFont.card(12) : FONT, getForeColor(), x, y, w, h, true, Align.center, true);
                    return;
                }
                if (isFrostedMatch() || (overMatch && !Forge.isMobileAdventureMode)) { //one tidy block: the biggest font that fits two lines, centred
                    if (!message.equals(frostedSource) || w != frostedW || h != frostedH) {
                        frostedSource = message;
                        frostedW = w;
                        frostedH = h;
                        frostedText = FROSTED_BREAKS.matcher(message.trim()).replaceAll("  \u00b7  ");
                        FSkinFont font = FONT;
                        for (int size = 14; size >= 11; size--) {
                            font = FSkinFont.card(size);
                            if (renderer.getWrappedBounds(frostedText, font, w).height <= Math.min(h, font.getLineHeight() * 2.1f)) { break; }
                        }
                        frostedFont = font;
                    }
                    renderer.drawText(g, frostedText, frostedFont, getForeColor(), x, y, w, h, y, h, true, Align.center, true);
                    return;
                }
                renderer.drawText(g, message, FONT, getForeColor(), x, y, w, h, y, h, true, Align.center, true);
            }
        }
    }
}
