package forge.screens.match.views;

/** Presentation only. Unrecognized prompts, banding and validation errors keep Forge's instructions. */
final class CombatGuide {
    private CombatGuide() {}

    record Choice(boolean attacking, String hint) {
        String label(boolean primary, String secondary, String original) {
            if (!attacking) { return primary ? "Confirm" : original; }
            boolean selected = "Call Back".equals(secondary);
            if (primary) { return selected ? "Attack" : "No attacks"; }
            return selected ? "Clear" : "Select all";
        }
    }

    static Choice choice(String text) {
        if (text == null || text.contains("\n")) { return null; }
        String attack = "Select creatures to attack ";
        String target = "or select player/card you wish to attack.";
        if (text.startsWith(attack) && text.endsWith(target)) {
            String defender = text.substring(attack.length(), text.length() - target.length()).trim();
            return new Choice(true, "Tap creatures to attack " + defender + ". Tap another target to switch.");
        }
        String block = "Select creatures to block ";
        String other = "or select another attacker to declare blockers for.";
        if (text.startsWith(block) && text.endsWith(other)) {
            String attacker = text.substring(block.length(), text.length() - other.length()).trim()
                    .replaceFirst(" \\([0-9]+\\)$", "");
            return new Choice(false, "Tap your creatures to block " + attacker + ", or tap another attacker.");
        }
        if ("Select another attacker to declare blockers for.".equals(text)) {
            return new Choice(false, "Tap an attacker, then tap your blocker. Confirm when done.");
        }
        return null;
    }

    static String priority(String phase, boolean ownTurn, int attackers) {
        return switch (phase) {
            case "MAIN1" -> ownTurn ? "Play cards now. Pass to move toward combat."
                    : "Their main phase. Play an instant, use an ability or pass.";
            case "COMBAT_BEGIN" -> ownTurn ? "Pass to choose attackers next."
                    : "Pass to let them choose attackers.";
            case "COMBAT_DECLARE_ATTACKERS" -> attackers == 0 ? "No attacks. Pass to continue."
                    : ownTurn ? "Attacks chosen. Pass to let them block."
                    : "Pass to choose blockers next.";
            case "COMBAT_DECLARE_BLOCKERS" -> attackers == 0 ? "No attacks. Pass to continue."
                    : "Blocks are set. Use a spell or ability, or pass before damage.";
            case "COMBAT_FIRST_STRIKE_DAMAGE" -> "First strike damage dealt. Act or pass.";
            case "COMBAT_DAMAGE" -> "Damage dealt. Pass to continue.";
            case "COMBAT_END" -> "Combat is ending. Pass to continue.";
            case "MAIN2" -> ownTurn ? "Combat is over. Play cards or pass."
                    : "Their combat is over. Act or pass.";
            case "END_OF_TURN" -> "Turn ending. Use an instant or ability, or pass.";
            case "UPKEEP", "DRAW" -> "Pass to continue toward the main phase.";
            default -> "Use an ability, play an instant or pass.";
        };
    }
}
