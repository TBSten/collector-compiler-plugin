package me.tbsten.collector.compiler.api

import me.tbsten.collector.compiler.ir.CollectedEntry
import me.tbsten.collector.compiler.ir.HintDiscovery
import org.jetbrains.kotlin.backend.common.extensions.DeclarationFinder
import org.jetbrains.kotlin.ir.builders.IrBuilderWithScope
import org.jetbrains.kotlin.ir.builders.irAs
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.builders.irGetObject
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.isNullableAny
import org.jetbrains.kotlin.name.ClassId

/**
 * API for other compiler plugins that need what a `Collector` collects. Experimental: it follows the Kotlin compiler
 * API, which is only guaranteed for the Kotlin version this plugin supports, and may change in any release.
 */
@RequiresOptIn("The compiler plugin API of Collector is experimental.", RequiresOptIn.Level.ERROR)
@Retention(AnnotationRetention.BINARY)
public annotation class ExperimentalCollectorCompilerApi

/** One item collected by a Collector, as seen from the file the lookup was made for. */
@ExperimentalCollectorCompilerApi
public class CollectedItem internal constructor(private val entry: CollectedEntry) {
    public enum class Kind { CLASS, FUNCTION, PROPERTY, ENUM_ENTRY }

    public val kind: Kind get() = Kind.valueOf(entry.identity.kind.name)

    /** The name shown to users; items are ordered by it. */
    public val fqName: String get() = entry.identity.fqName

    /** The name of the module that declares the item. */
    public val module: String get() = entry.identity.module

    /** The annotations X the item is collected through. */
    public val annotations: List<ClassId> get() = entry.annotations

    /**
     * An expression of [elementType], T of the Collector, that evaluates to the item. It is the only way to refer to
     * the item: its declaration may be private or in another module.
     */
    public fun access(builder: IrBuilderWithScope, elementType: IrType): IrExpression {
        val call = builder.irCall(entry.asFunction).apply { arguments[0] = builder.irGetObject(entry.holder) }
        return if (call.type.isNullableAny() && !elementType.isNullableAny()) builder.irAs(call, elementType) else call
    }
}

/**
 * Finds the items of Collectors from the hints of the module and of its classpath.
 *
 * [finder] must be `pluginContext.finderForSource(file)` of the file the result is used in: that records the lookups
 * for incremental compilation. The items are only usable once the Collector plugin has declared its holders (FIR), so
 * the order of the IR extensions does not matter.
 */
@ExperimentalCollectorCompilerApi
public class CollectedItems(finder: DeclarationFinder) {
    private val discovery = HintDiscovery(finder)

    /** The items of [collector], sorted by FQN. */
    public fun of(collector: ClassId): List<CollectedItem> = discovery.entriesFor(collector).map(::CollectedItem)

    /** The items of every Collector declared with [tag], sorted by FQN; one entry per item. */
    public fun ofTag(tag: String): List<CollectedItem> = discovery.entriesForTag(tag).map(::CollectedItem)
}
