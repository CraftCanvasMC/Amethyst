package io.canvasmc.amethyst.mod.common.command;

import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

public final class Text {
    private final String content;
    private final List<Text> children = new ArrayList<>();

    private int color = -1;
    private boolean bold;
    private boolean underlined;
    private boolean struck;

    @Nullable
    private String suggestion;

    @Nullable
    private Text hoverText;

    private Text(final String content) {
        this.content = content;
    }

    public static Text empty() {
        return new Text("");
    }

    public static Text literal(final String content) {
        return new Text(content);
    }

    public Text append(final Text child) {
        children.add(child);
        return this;
    }

    public Text append(final String child) {
        return append(literal(child));
    }

    public Text color(final int color) {
        this.color = color;
        return this;
    }

    public Text bold() {
        bold = true;
        return this;
    }

    public Text underlined() {
        underlined = true;
        return this;
    }

    public Text struck() {
        struck = true;
        return this;
    }

    public Text suggest(final String command) {
        suggestion = command;
        return this;
    }

    public Text hover(final Text text) {
        hoverText = text;
        return this;
    }

    public String content() {
        return content;
    }

    public List<Text> children() {
        return children;
    }

    public int color() {
        return color;
    }

    public boolean isBold() {
        return bold;
    }

    public boolean isUnderlined() {
        return underlined;
    }

    public boolean isStruck() {
        return struck;
    }

    @Nullable
    public String suggestion() {
        return suggestion;
    }

    @Nullable
    public Text hoverText() {
        return hoverText;
    }
}
