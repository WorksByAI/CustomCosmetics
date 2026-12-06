package com.customcosmetics.dungeon.annotations

import com.customcosmetics.dungeon.module.Module
/**
 * Keeps [Module] active ignoring its disabled state
 */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS)
annotation class AlwaysActive