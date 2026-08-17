package slooth.parley.chat

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import net.fabricmc.loader.api.FabricLoader
import java.io.File

object PlayerTranslateMemory {

    enum class PlayerOverride { ALWAYS, NEVER, DEFAULT }

    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val file: File get() = FabricLoader.getInstance()
        .configDir.resolve("parley-players.json").toFile()

    private val overrides: MutableMap<String, PlayerOverride> = mutableMapOf()

    fun load() {
        if (!file.exists()) return
        try {
            val type = object : TypeToken<Map<String, String>>() {}.type
            val raw: Map<String, String> = gson.fromJson(file.readText(), type) ?: return
            overrides.clear()
            raw.forEach { (k, v) ->
                try { overrides[k.lowercase()] = PlayerOverride.valueOf(v) } catch (_: Exception) {}
            }
        } catch (_: Exception) {}
    }

    fun save() {
        file.parentFile?.mkdirs()
        file.writeText(gson.toJson(overrides.mapValues { it.value.name }))
    }

    fun getOverride(playerName: String): PlayerOverride =
        overrides[playerName.lowercase()] ?: PlayerOverride.DEFAULT

    fun setOverride(playerName: String, override: PlayerOverride) {
        val key = playerName.lowercase()
        if (override == PlayerOverride.DEFAULT) overrides.remove(key)
        else overrides[key] = override
        save()
    }

    fun cycle(playerName: String) {
        val current = getOverride(playerName)
        val next = when (current) {
            PlayerOverride.DEFAULT -> PlayerOverride.ALWAYS
            PlayerOverride.ALWAYS -> PlayerOverride.NEVER
            PlayerOverride.NEVER -> PlayerOverride.DEFAULT
        }
        setOverride(playerName, next)
    }
}
