package com.supermartijn642.wormhole.preview;

import com.supermartijn642.papyrus.api.screen.*;
import com.supermartijn642.papyrus.api.screen.preview.PreviewContext;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeConfig;
import com.supermartijn642.wormhole.generator.CoalGeneratorBlockEntity;
import com.supermartijn642.wormhole.generator.EnderGeneratorBlockEntity;
import com.supermartijn642.wormhole.generator.GeneratorBlockEntity;
import net.minecraft.world.item.ItemStack;

class GeneratorView {

    static final int STORAGE_WIDTH = 8, SQUARE_SIZE = 6;
    private static final int RANGE_COLOR = 0x4093dbff, ENERGY_LINE_COLOR = 0x80ffbf45;
    private static final int MIN_CYCLE_MILLIS = 500;
    private static final int ENERGY_DOT_COUNT = 3, ENERGY_DOT_MILLIS = 1500;

    private final PreviewContext values;
    private final boolean ender;
    final ItemStack generator, energyCell = new ItemStack(Wormhole.basic_energy_cell);
    private final AnimatedValue range = new AnimatedValue(0, 200, false);
    private int cellX, cellY, markerSize;
    private boolean squares;

    private boolean outdated = true;
    private int lastPower, lastCapacity, lastFuelEnergy, fillTime;
    public String nameText, cellNameText, capacityText, fillText, fuelText, shortFuelText;

    public GeneratorView(PreviewContext values, boolean ender){
        this.values = values;
        this.ender = ender;
        this.generator = new ItemStack(ender ? Wormhole.ender_generator : Wormhole.coal_generator);
    }

    public void markOutdated(){
        this.outdated = true;
    }

    public void updateTexts(TextMetrics metrics){
        int power = this.values.get(this.ender ? WormholeConfig.enderGeneratorPower : WormholeConfig.coalGeneratorPower);
        int capacity = this.values.get(this.ender ? WormholeConfig.enderGeneratorCapacity : WormholeConfig.coalGeneratorCapacity);
        int burnTime = this.ender ? EnderGeneratorBlockEntity.getBurnTime(this.values.get(WormholeConfig.enderGeneratorEnergyPerPearl), power) : CoalGeneratorBlockEntity.COAL_BURN_TIME;
        int fuelEnergy = burnTime * power;
        if(!this.outdated && power == this.lastPower && capacity == this.lastCapacity && fuelEnergy == this.lastFuelEnergy)
            return;

        this.outdated = false;
        this.lastPower = power;
        this.lastCapacity = capacity;
        this.lastFuelEnergy = fuelEnergy;
        this.fillTime = GeneratorBlockEntity.getFillTime(capacity, power);
        this.nameText = WormholePreviews.getName(this.generator);
        this.cellNameText = WormholePreviews.getName(this.energyCell);
        this.capacityText = WormholePreviews.formatEnergy(metrics, capacity);
        this.fillText = WormholePreviews.text(metrics, "generator.fill_time", WormholePreviews.formatTime(metrics, this.fillTime));
        String fuelKey = this.ender ? "generator.per_pearl" : "generator.per_coal", fuelEnergyText = WormholePreviews.formatEnergy(metrics, fuelEnergy);
        this.fuelText = WormholePreviews.text(metrics, fuelKey, fuelEnergyText);
        this.shortFuelText = WormholePreviews.text(metrics, fuelKey + ".short", fuelEnergyText);
    }

    public void renderGrid(DrawContext context, int x, int y, int size){
        AnimationClock clock = context.getClock();
        int targetRange = this.values.get(this.ender ? WormholeConfig.enderGeneratorRange : WormholeConfig.coalGeneratorRange);
        if(this.range.getTarget() == 0)
            this.range.jump(targetRange);
        else
            this.range.set(targetRange, clock);
        float range = this.range.get(clock);
        float block = size / (2 * range + 3), middle = size / 2f;

        context.fill(x, y, size, size, ThemeColour.CARD.argb());
        int lineColor = ThemeColour.SEPARATOR.argb();
        for(float offset = block / 2; offset < middle; offset += block){
            int before = Math.round(middle - offset), after = Math.round(middle + offset);
            context.fill(x + before, y, 1, size, lineColor);
            context.fill(x + after, y, 1, size, lineColor);
            context.fill(x, y + before, size, 1, lineColor);
            context.fill(x, y + after, size, 1, lineColor);
        }
        int rangeStart = Math.round(middle - (range + 0.5f) * block), rangeSize = Math.round(middle + (range + 0.5f) * block) - rangeStart;
        context.fill(x + rangeStart, y + rangeStart, rangeSize, rangeSize, RANGE_COLOR);
        context.outline(x + rangeStart, y + rangeStart, rangeSize, rangeSize, ThemeColour.CYAN.argb());

        // The cell is in the corner of the range, as far from the generator as possible
        int centerX = x + size / 2, centerY = y + size / 2, distance = Math.round(range * block);
        this.cellX = centerX + distance;
        this.cellY = centerY - distance;
        context.line(centerX, centerY, this.cellX, this.cellY, 2, ENERGY_LINE_COLOR);
        // Larger icons only when the blocks don't cover each other
        int iconSize = WormholePreviews.iconSize(Math.min(size / 3, distance * 4 / 3));
        // Items on top of each other can't be told apart, small grids only get squares
        this.squares = distance < iconSize * 3 / 4;
        this.markerSize = this.squares ? SQUARE_SIZE : iconSize;
        if(clock.getMode() == AnimationMode.ON){
            int dotSize = this.squares ? 2 : 4;
            for(int i = 0; i < ENERGY_DOT_COUNT; i++){
                float progress = (float)((clock.getMillis() + i * ENERGY_DOT_MILLIS / ENERGY_DOT_COUNT) % ENERGY_DOT_MILLIS) / ENERGY_DOT_MILLIS;
                int dotOffset = Math.round(distance * progress);
                context.fill(centerX + dotOffset - dotSize / 2, centerY - dotOffset - dotSize / 2, dotSize, dotSize, ThemeColour.AMBER.argb());
            }
        }
        if(this.squares){
            drawSquare(context, centerX, centerY, ThemeColour.TEXT.argb());
            drawSquare(context, this.cellX, this.cellY, ThemeColour.AMBER.argb());
        }else{
            context.item(this.generator, centerX - this.markerSize / 2, centerY - this.markerSize / 2, this.markerSize);
            context.item(this.energyCell, this.cellX - this.markerSize / 2, this.cellY - this.markerSize / 2, this.markerSize);
        }
    }

    static void drawSquare(DrawContext context, int centerX, int centerY, int color){
        context.fill(centerX - SQUARE_SIZE / 2, centerY - SQUARE_SIZE / 2, SQUARE_SIZE, SQUARE_SIZE, color);
        context.outline(centerX - SQUARE_SIZE / 2, centerY - SQUARE_SIZE / 2, SQUARE_SIZE, SQUARE_SIZE, 0xff000000);
    }

    public boolean marksWithSquares(){
        return this.squares;
    }

    public boolean isOnCell(int x, int y){
        return Math.abs(x - this.cellX) <= this.markerSize / 2 && Math.abs(y - this.cellY) <= this.markerSize / 2;
    }

    public void renderStorage(DrawContext context, int x, int y, int height){
        AnimationClock clock = context.getClock();
        float filled = 1;
        if(clock.getMode() == AnimationMode.ON){
            long cycle = Math.max(MIN_CYCLE_MILLIS, this.fillTime * 50L);
            filled = (float)(clock.getMillis() % cycle) / cycle;
        }
        int filledHeight = Math.round((height - 2) * filled);
        context.fill(x, y, STORAGE_WIDTH, height, ThemeColour.CARD.argb());
        context.outline(x, y, STORAGE_WIDTH, height, ThemeColour.TEXT_DISABLED.argb());
        context.fill(x + 1, y + height - 1 - filledHeight, STORAGE_WIDTH - 2, filledHeight, ThemeColour.AMBER.argb());
    }
}
