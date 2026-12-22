package com.akashiic.bellow.core.limits;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.akashiic.bellow.api.DeepConstants;

/**
 * The list of places where other mods write the vanilla world height (0 and 255/256) into their code. One line per
 * method, in {@code height_limits.txt}:
 *
 * <pre>
 * some/mod/ClassName method(descriptor) world edit edit ...
 * </pre>
 *
 * {@code world} says where the method finds its world: {@code this} or {@code p<slot>} (a local variable slot),
 * optionally followed by fields, {@code this.context:Lsome/Type;.world:Lnet/minecraft/world/World;}. The object may be
 * anything {@link com.akashiic.bellow.compat.HeightLimits} understands. {@code any} is for code that knows no world
 * (validation of a packet or of saved data): the widest limits any world can have.
 * <p>
 * An {@code edit} is {@code <shift>:<site>#<index>/<count>}: the {@code index}-th of the {@code count} places in the
 * method that match {@code site} is moved.
 * <ul>
 * <li>shift: {@code lo} adds the floor of the world, {@code hi} the layers above Y 255, {@code span} the number of
 * extra layers (for a height used as a size), {@code base} minus the floor (Y to array index);</li>
 * <li>site: {@code z} an int compared with zero ({@code < <= > >=}), {@code e} an int tested {@code == 0} or
 * {@code != 0}, {@code h} a call to {@code getHeight()} or {@code getActualHeight()}, {@code f.name} a read of an int
 * field, {@code i<slot>} a read of an int local variable, or a constant: {@code 255}, {@code 256.0} (double),
 * {@code 1.0f}.</li>
 * </ul>
 * The count is a version check: when it does not match, the mod is not the one the line was written for and the method
 * is left alone.
 */
public final class HeightLimitTable {

    enum Shift {

        LO("floor", DeepConstants.ABSOLUTE_MIN_Y),
        HI("aboveVanilla", DeepConstants.ABSOLUTE_MAX_Y - 256),
        SPAN("extraLayers", DeepConstants.ABSOLUTE_MAX_Y - 256 - DeepConstants.ABSOLUTE_MIN_Y),
        BASE("belowZero", -DeepConstants.ABSOLUTE_MIN_Y);

        /** Method of {@code HeightLimits} that answers it for one world. */
        final String method;
        /** The answer when there is no world to ask. */
        final int widest;

        Shift(String method, int widest) {
            this.method = method;
            this.widest = widest;
        }
    }

    static final class Edit {

        final Shift shift;
        final String site;
        final int index;
        final int count;

        Edit(Shift shift, String site, int index, int count) {
            this.shift = shift;
            this.site = site;
            this.index = index;
            this.count = count;
        }
    }

    static final class Entry {

        final String owner;
        final String name;
        final String desc;
        final String world;
        final List<Edit> edits = new ArrayList<>();

        Entry(String owner, String name, String desc, String world) {
            this.owner = owner;
            this.name = name;
            this.desc = desc;
            this.world = world;
        }

        @Override
        public String toString() {
            return owner + "." + name + desc;
        }
    }

    private static final Pattern EDIT = Pattern.compile("(lo|hi|span|base):([^#]+)#(\\d+)/(\\d+)");

    private HeightLimitTable() {}

    /** Reads the table, keyed by class name with dots. */
    static Map<String, List<Entry>> load(InputStream in) throws IOException {
        Map<String, List<Entry>> table = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                Entry entry = parse(line);
                table.computeIfAbsent(entry.owner.replace('/', '.'), k -> new ArrayList<>())
                    .add(entry);
            }
        }
        return table;
    }

    static Entry parse(String line) {
        String[] part = line.split("\\s+");
        int paren = part.length < 4 ? -1 : part[1].indexOf('(');
        if (paren <= 0) throw new IllegalArgumentException("Bad height limit line: " + line);
        Entry entry = new Entry(part[0], part[1].substring(0, paren), part[1].substring(paren), part[2]);
        for (int i = 3; i < part.length; i++) {
            Matcher edit = EDIT.matcher(part[i]);
            if (!edit.matches()) throw new IllegalArgumentException("Bad edit " + part[i] + " in: " + line);
            int index = Integer.parseInt(edit.group(3));
            int count = Integer.parseInt(edit.group(4));
            if (index >= count) throw new IllegalArgumentException("Bad index " + part[i] + " in: " + line);
            entry.edits.add(
                new Edit(
                    Shift.valueOf(
                        edit.group(1)
                            .toUpperCase(Locale.ROOT)),
                    edit.group(2),
                    index,
                    count));
        }
        return entry;
    }
}
