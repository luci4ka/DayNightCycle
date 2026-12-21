package ru.terracraft.daynightcycle.config;

import de.exlll.configlib.Comment;
import de.exlll.configlib.Configuration;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Пользовательские данные игроков (players.yml).
 */
@Configuration
public class PlayerDataConfig {

    @Comment("""
            Личный язык игроков: UUID → код языка.
            Управляется командой /dnc lang <код>.
            """)
    public Map<String, String> languages = new LinkedHashMap<>();
}
