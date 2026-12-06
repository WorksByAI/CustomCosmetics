package com.customcosmetics.dungeon.api.events

import com.customcosmetics.dungeon.api.events.core.CancellableEvent
import com.customcosmetics.dungeon.api.events.core.Event
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.minecraft.client.DeltaTracker
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.world.entity.Entity as McEntity

abstract class RenderEvent {
    class World(val ctx: LevelRenderContext) : Event()
    class Overlay(val ctx: GuiGraphicsExtractor, val tickCounter: DeltaTracker) : Event()
    class Entity(val entity: McEntity) : CancellableEvent()
}