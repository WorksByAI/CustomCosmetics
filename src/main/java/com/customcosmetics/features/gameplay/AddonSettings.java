// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.gameplay;

import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/** Settings an optional addon can expose using the same controls as the host. */
public final class AddonSettings {
    public enum Kind { TOGGLE, INTEGER, LONG, DECIMAL_TENTHS, TEXT, ENUM, NOTE, GROUP, KEY, ACTION, COLOR, DECIMAL_THOUSANDTHS }

    public static final class Entry<T> {
        public final Component label;
        public final Kind kind;
        public T value;
        public T defaultValue;
        public long min, max;
        public List<T> choices = List.of();
        public List<Entry<?>> children = List.of();
        public boolean expanded;
        public boolean fullWidth;
        public Component[] tooltip = {};
        private Function<T,Component> text = value -> Component.literal(String.valueOf(value));
        private Consumer<T> save = ignored -> {};

        private Entry(Component label, Kind kind, T value) {
            this.label = label;
            this.kind = kind;
            this.value = value;
            this.defaultValue = value;
        }

        public Entry<T> setTooltip(Component... tooltip) { this.tooltip = tooltip.clone(); return this; }
        public Entry<T> setDefaultValue(T value) { defaultValue = value; return this; }
        public Entry<T> setTextGetter(Function<T,Component> formatter) { text = formatter; return this; }
        public Entry<T> setEnumNameProvider(Function<T,Component> formatter) { return setTextGetter(formatter); }
        public Entry<T> setSaveConsumer(Consumer<T> save) { this.save = save; return this; }
        public Entry<T> setMin(long value) { min = value; return this; }
        public Entry<T> setMax(long value) { max = value; return this; }
        public Entry<T> setExpanded(boolean value) { expanded = value; return this; }
        public Entry<T> setFullWidth() { fullWidth = true; return this; }
        public Component text() { return text.apply(value); }
        public void update(T next) { value = next; save.accept(next); }
        public void cycle() { update(choices.get((choices.indexOf(value) + 1) % choices.size())); }
    }

    public static final class Category {
        public final Component label;
        private final List<Entry<?>> entries = new ArrayList<>();
        private Category(Component label) { this.label = label; }
        public void addEntry(Entry<?> option) { entries.add(option); }
        public List<Entry<?>> entries() { return List.copyOf(entries); }
    }

    private final List<Category> categories = new ArrayList<>();
    public List<Category> categories() { return List.copyOf(categories); }
    public Category category(Component name) {
        var category = new Category(name);
        categories.add(category);
        return category;
    }

    public Entry<Boolean> startBooleanToggle(Component label, boolean value) {
        return new Entry<>(label,Kind.TOGGLE,value);
    }

    public Entry<Integer> startIntSlider(Component label, int value, int min, int max) {
        return new Entry<>(label,Kind.INTEGER,value).setMin(min).setMax(max);
    }

    public Entry<Double> startDecimalSlider(Component label, double value, int minimumTenths, int maximumTenths) {
        return new Entry<>(label, Kind.DECIMAL_TENTHS, value).setMin(minimumTenths).setMax(maximumTenths);
    }

    public Entry<Double> startPreciseDecimalSlider(Component label, double value, int minimumThousandths, int maximumThousandths) {
        return new Entry<>(label, Kind.DECIMAL_THOUSANDTHS, value).setMin(minimumThousandths).setMax(maximumThousandths);
    }

    public Entry<Integer> startIntField(Component label, int value) {
        return startIntSlider(label,value,Integer.MIN_VALUE,Integer.MAX_VALUE);
    }

    public Entry<Long> startLongSlider(Component label, long value, long min, long max) {
        return new Entry<>(label,Kind.LONG,value).setMin(min).setMax(max);
    }

    public Entry<String> startStrField(Component label, String value) {
        return new Entry<>(label,Kind.TEXT,value);
    }

    public Entry<Integer> startColorField(Component label, int rgb) {
        return new Entry<>(label,Kind.COLOR,rgb & 0xFFFFFF);
    }

    public Entry<Runnable> action(Component label, Runnable action) {
        return new Entry<>(label,Kind.ACTION,action);
    }

    public <E extends Enum<E>> Entry<E> startEnumSelector(Component label, Class<E> type, E value) {
        var entry = new Entry<>(label,Kind.ENUM,value);
        entry.choices = List.of(type.getEnumConstants());
        return entry;
    }

    public Entry<Void> startTextDescription(Component label) {
        return new Entry<>(label,Kind.NOTE,null);
    }

    public Entry<Void> startSubCategory(Component label, List<Entry<?>> options) {
        var entry = new Entry<Void>(label,Kind.GROUP,null);
        entry.children = List.copyOf(options);
        return entry;
    }

    public Entry<KeyMapping> fillKeybindingField(Component label, KeyMapping mapping) {
        return new Entry<>(label,Kind.KEY,mapping);
    }
}
