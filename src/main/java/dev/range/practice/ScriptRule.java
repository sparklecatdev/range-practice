package dev.range.practice;

final class ScriptRule {
    enum Trigger {
        TARGET("New target"), LOW_HEALTH("Low health"), KILL("Mob kill");

        final String label;

        Trigger(String label) {
            this.label = label;
        }
    }

    enum Action {
        MIDDLE_SLOT("Select middle hotbar"), SOUP("Use healing soup"),
        EGG("Throw egg"), REFILL("Refill splash potion");

        final String label;

        Action(String label) {
            this.label = label;
        }
    }

    static final int LIMIT = 12;
    static final int DEFAULT_COOLDOWN = 20;
    boolean enabled = true;
    Trigger trigger = Trigger.TARGET;
    Action action = Action.MIDDLE_SLOT;
    int cooldown = DEFAULT_COOLDOWN;
    int nextTick;
}
