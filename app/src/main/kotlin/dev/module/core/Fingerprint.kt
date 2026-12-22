package dev.module.core

import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.query.matchers.ClassMatcher
import org.luckypray.dexkit.query.matchers.FieldMatcher
import org.luckypray.dexkit.query.matchers.MethodMatcher
import org.luckypray.dexkit.result.ClassData
import org.luckypray.dexkit.result.FieldData
import org.luckypray.dexkit.result.MethodData
import org.luckypray.dexkit.util.DexSignUtil
import org.luckypray.dexkit.wrap.DexClass
import org.luckypray.dexkit.wrap.DexField
import org.luckypray.dexkit.wrap.DexMethod
import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.Method
import kotlin.jvm.internal.CallableReference
import kotlin.jvm.internal.ClassBasedDeclarationContainer
import kotlin.reflect.KProperty

class Fingerprint<T> internal constructor(private val find: PatchContext.(property: KProperty<*>) -> T) {
    private var result: Result<T>? = null

    @Synchronized
    operator fun getValue(thisRef: Any?, property: KProperty<*>): T {
        // Failures are kept too, so a hook that runs often never repeats a search.
        val known = result ?: runCatching { search(property) }.also { result = it }
        return known.getOrThrow()
    }

    private fun search(property: KProperty<*>): T = try {
        PatchContext.current.find(property)
    } catch (e: FingerprintException) {
        throw e
    } catch (e: Exception) {
        throw FingerprintException("Fingerprint '${property.name}' failed: ${e.message}", e)
    }
}

fun classFingerprint(rules: ClassMatcher.() -> Unit): Fingerprint<Class<*>> = Fingerprint {
    findClasses(rules).onlyMatch(it.name).getInstance(classLoader)
}

fun classesFingerprint(rules: ClassMatcher.() -> Unit): Fingerprint<List<Class<*>>> = Fingerprint {
    findClasses(rules).atLeastOneMatch(it.name).map { found -> found.getInstance(classLoader) }
}

fun methodFingerprint(rules: MethodMatcher.() -> Unit): Fingerprint<Method> = Fingerprint {
    findMethods(rules).onlyMatch(it.name).getMethodInstance(classLoader)
}

fun methodsFingerprint(rules: MethodMatcher.() -> Unit): Fingerprint<List<Method>> = Fingerprint {
    findMethods(rules).atLeastOneMatch(it.name).map { found -> found.getMethodInstance(classLoader) }
}

fun constructorFingerprint(rules: MethodMatcher.() -> Unit): Fingerprint<Constructor<*>> = Fingerprint {
    findConstructors(rules).onlyMatch(it.name).getConstructorInstance(classLoader)
}

fun constructorsFingerprint(rules: MethodMatcher.() -> Unit): Fingerprint<List<Constructor<*>>> = Fingerprint {
    findConstructors(rules).atLeastOneMatch(it.name).map { found -> found.getConstructorInstance(classLoader) }
}

fun fieldFingerprint(rules: FieldMatcher.() -> Unit): Fingerprint<Field> = Fingerprint {
    findFields(rules).onlyMatch(it.name).getFieldInstance(classLoader)
}

fun fieldsFingerprint(rules: FieldMatcher.() -> Unit): Fingerprint<List<Field>> = Fingerprint {
    findFields(rules).atLeastOneMatch(it.name).map { found -> found.getFieldInstance(classLoader) }
}

fun classFrom(search: DexScope.() -> ClassData): Fingerprint<Class<*>> = Fingerprint {
    dexkit.getClassDirect(it.cacheKey) { DexScope(this).search() }.getInstance(classLoader)
}

fun methodFrom(search: DexScope.() -> MethodData): Fingerprint<Method> = Fingerprint {
    dexkit.getMethodDirect(it.cacheKey) { DexScope(this).search() }.getMethodInstance(classLoader)
}

fun constructorFrom(search: DexScope.() -> MethodData): Fingerprint<Constructor<*>> = Fingerprint {
    dexkit.getMethodDirect(it.cacheKey) { DexScope(this).search() }.getConstructorInstance(classLoader)
}

fun fieldFrom(search: DexScope.() -> FieldData): Fingerprint<Field> = Fingerprint {
    dexkit.getFieldDirect(it.cacheKey) { DexScope(this).search() }.getFieldInstance(classLoader)
}

class DexScope(val dexkit: DexKitBridge) {
    val Class<*>.data: ClassData get() = checkNotNull(dexkit.getClassData(this)) { "$this is not part of the app" }
    val Method.data: MethodData get() = checkNotNull(dexkit.getMethodData(this)) { "$this is not part of the app" }
    val Constructor<*>.data: MethodData get() = checkNotNull(dexkit.getMethodData(this)) { "$this is not part of the app" }
    val Field.data: FieldData get() = checkNotNull(dexkit.getFieldData(this)) { "$this is not part of the app" }
}

val Method.descriptor: String get() = DexSignUtil.getDescriptor(this)
val Constructor<*>.descriptor: String get() = DexSignUtil.getDescriptor(this)
val Field.descriptor: String get() = DexSignUtil.getDescriptor(this)

private fun PatchContext.findClasses(rules: ClassMatcher.() -> Unit): List<DexClass> =
    dexkit.getClassesOrEmpty { matcher(rules) }

private fun PatchContext.findMethods(rules: MethodMatcher.() -> Unit): List<DexMethod> =
    dexkit.getMethodsOrEmpty { matcher(rules) }.filter { it.isMethod }

private fun PatchContext.findConstructors(rules: MethodMatcher.() -> Unit): List<DexMethod> =
    dexkit.getMethodsOrEmpty { matcher { rules(); name("<init>") } }

private fun PatchContext.findFields(rules: FieldMatcher.() -> Unit): List<DexField> =
    dexkit.getFieldsOrEmpty { matcher(rules) }

internal val KProperty<*>.cacheKey: String
    get() = with(this as CallableReference) { "${(owner as ClassBasedDeclarationContainer).jClass.name}.$name.$signature" }

internal fun <T> List<T>.atLeastOneMatch(name: String): List<T> =
    ifEmpty { throw FingerprintException("Fingerprint '$name' matches nothing: remove or loosen a rule") }

internal fun <T> List<T>.onlyMatch(name: String): T =
    atLeastOneMatch(name).singleOrNull() ?: throw FingerprintException(
        "Fingerprint '$name' matches $size, needs exactly 1: add a rule\n" + take(10).joinToString("\n") { "  $it" }
    )

class FingerprintException(message: String, cause: Throwable? = null) : Exception(message, cause)
