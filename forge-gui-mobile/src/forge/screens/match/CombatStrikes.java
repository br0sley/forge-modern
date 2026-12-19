package forge.screens.match;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.IntMap;
import forge.Graphics;
import forge.card.CardRenderer;
import forge.game.GameEntityView;
import forge.game.card.CardView;
import forge.game.event.GameEventBlockersDeclared;
import forge.game.player.PlayerView;
import forge.gui.control.PlaybackSpeed;
import forge.screens.match.views.VCardDisplayArea.CardAreaPanel;
import forge.toolbox.FCardPanel;

/** One visual strike per attacker. The model and touch targets remain in their normal positions. */
final class CombatStrikes {
    private static final float DURATION = 0.54f;
    private static final float CONTACT = 0.48f;
    private static final Color SHADOW = new Color(0, 0, 0, 0.32f);
    private final IntMap<Strike> active = new IntMap<>();

    private static final class Strike {
        final CardAreaPanel panel;
        final Vector2 target;
        final Color spark = new Color(1f, 0.82f, 0.42f, 1f);
        float elapsed;

        Strike(CardAreaPanel panel, Vector2 target, float delay) {
            this.panel = panel;
            this.target = target;
            elapsed = -delay;
        }
    }

    void start(GameEventBlockersDeclared event) {
        if (CardFlightOverlay.style() == CardFlightOverlay.Style.OFF
                || MatchController.instance.getGameSpeed() == PlaybackSpeed.FAST) { return; }
        for (var group : event.blockers().entrySet()) {
            for (var attacker : group.getValue().keySet()) {
                if (active.containsKey(attacker.getId())) { continue; }
                CardAreaPanel panel = CardAreaPanel.onField(attacker);
                if (panel == null) { continue; }
                Vector2 from = panel.getTargetingArrowOrigin();
                if (from == null || !TargetingOverlay.isVisible(from.x, from.y)) { continue; }
                // PhaseHandler uses the attacker itself as the unblocked sentinel.
                // A multi-block gets one lunge at the first visible blocker.
                for (CardView blocker : group.getValue().get(attacker)) {
                    GameEntityView target = blocker.getId() == attacker.getId() ? group.getKey() : blocker;
                    Vector2 to = destination(target);
                    if (to == null) { continue; }
                    active.put(attacker.getId(), new Strike(panel, to, Math.min(5, active.size) * 0.065f));
                    break;
                }
            }
        }
        if (active.size > 0) { Gdx.graphics.requestRendering(); }
    }

    private static Vector2 destination(GameEntityView target) {
        if (target instanceof PlayerView player) {
            var owner = MatchScreen.getPlayerPanel(player);
            return owner == null ? null : owner.getTargetingArrowOrigin();
        }
        if (target instanceof CardView card) {
            var panel = CardAreaPanel.onField(card);
            if (panel == null) { return null; }
            Vector2 to = panel.getTargetingArrowOrigin();
            if (to != null && TargetingOverlay.isVisible(to.x, to.y)) { return to; }
        }
        return null;
    }

    boolean inFlight(CardAreaPanel panel) {
        if (active.size == 0) { return false; }
        Strike strike = active.get(panel.getCard().getId());
        return strike != null && strike.panel == panel && strike.elapsed >= 0;
    }

    void draw(Graphics g) {
        if (active.size == 0) { return; }
        float dt = Math.min(0.05f, Gdx.graphics.getDeltaTime());
        var it = active.values();
        while (it.hasNext()) {
            Strike s = it.next();
            if (s.elapsed >= DURATION || CardAreaPanel.onField(s.panel.getCard()) != s.panel) {
                it.remove();
                continue;
            }
            if (s.elapsed >= 0) { drawStrike(g, s, s.elapsed / DURATION); }
            s.elapsed += dt;
        }
        Gdx.graphics.requestRendering();
    }

    private static void drawStrike(Graphics g, Strike s, float t) {
        CardAreaPanel panel = s.panel;
        float h = panel.getHeight() - 2 * FCardPanel.PADDING;
        float w = h / FCardPanel.ASPECT_RATIO;
        float x = panel.screenPos.x + FCardPanel.PADDING + (panel.isTapped() ? h : w) / 2;
        float y = panel.screenPos.y + FCardPanel.PADDING + h - (panel.isTapped() ? w : h) / 2;
        float dx = s.target.x - x, dy = s.target.y - y;
        float distance = Math.max(1f, Vector2.len(dx, dy));
        // Brief pullback, accelerating dive, then an eased recovery.
        float u = Math.min(1, t / CONTACT);
        float back = Math.max(0, (t - CONTACT) / (1 - CONTACT));
        float reach = Math.max(0.4f, 1 - h * 0.36f / distance);
        float travel = reach * (u * u - back * (2 - back)) - 0.16f * MathUtils.sin(MathUtils.PI * u);
        float lift = MathUtils.sin(MathUtils.PI * (t < CONTACT ? u : back));
        float cx = x + dx * travel;
        float cy = y + dy * travel;
        float arc = lift * Math.min(h * 0.35f, distance * 0.14f);
        g.fillCircle(SHADOW, cx, cy + h * 0.21f, w * (0.41f - lift * 0.10f));
        cx -= dy / distance * arc;
        cy += dx / distance * arc;
        float scale = 1 + lift * (t < CONTACT ? 0.24f : 0.10f);
        float angle = panel.strikeAngle() * (1 - travel) + lift * 9 * Math.signum(dx);
        g.startRotateTransform(cx, cy, angle);
        try {
            CardRenderer.drawCardWithOverlays(g, panel.getCard(), cx - w * scale / 2, cy - h * scale / 2,
                    w * scale, h * scale, CardRenderer.CardStackPosition.Top);
        } finally {
            g.endTransform();
        }
        if (back > 0 && back < 0.55f) {
            float burst = back / 0.55f;
            s.spark.a = 1 - burst;
            for (int i = 0; i < 8; i++) {
                float a = i * MathUtils.PI / 4;
                float vx = MathUtils.cos(a) * w, vy = MathUtils.sin(a) * w;
                float r = 0.12f + burst * 0.4f;
                g.drawLine(Math.max(1, w * 0.025f), s.spark, s.target.x + vx * r, s.target.y + vy * r,
                        s.target.x + vx * (r + 0.18f), s.target.y + vy * (r + 0.18f));
            }
        }
    }
}
