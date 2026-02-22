package com.ollamachat.util

import com.ollamachat.ui.screens.settings.SystemPromptProfile
import org.yaml.snakeyaml.DumperOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.nodes.Tag

object YamlUtils {
    private val yaml: Yaml by lazy {
        val options = DumperOptions()
        options.defaultFlowStyle = DumperOptions.FlowStyle.BLOCK
        options.isPrettyFlow = true
        Yaml(options)
    }

    fun toYaml(profiles: List<SystemPromptProfile>): String {
        val data = profiles.map { profile ->
            mapOf(
                "id" to profile.id,
                "name" to profile.name,
                "category" to profile.category,
                "description" to profile.description,
                "instruction" to profile.instruction
            )
        }
        return yaml.dump(data)
    }

    fun fromYaml(yamlString: String): List<SystemPromptProfile> {
        return try {
            val list = yaml.load<List<Map<String, String>>>(yamlString)
            list.map { map ->
                SystemPromptProfile(
                    id = map["id"] ?: "",
                    name = map["name"] ?: "",
                    category = map["category"] ?: "",
                    description = map["description"] ?: "",
                    instruction = map["instruction"] ?: ""
                )
            }.filter { it.id.isNotEmpty() }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
