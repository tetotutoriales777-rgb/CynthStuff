package com.cynthistuff.mission;

import com.cynthistuff.CynthiStuff;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Level;

/** Las 3 diarias activas (2 normales y 1 media-dificil). Se conservan al reiniciar. */
final class DailyRotation {

    private final CynthiStuff plugin;
    private final MissionRegistry registry;
    private final File file;
    private long start;
    private List<String> ids;

    DailyRotation(CynthiStuff plugin, MissionRegistry registry) {
        this.plugin = plugin;
        this.registry = registry;
        this.file = new File(plugin.getDataFolder(), "rotacion.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        this.start = yaml.getLong("inicio");
        this.ids = yaml.getStringList("misiones");
    }

    private long periodMillis() {
        return Math.max(1, plugin.getConfig().getLong("misiones.rotacion-minutos", 120)) * 60_000L;
    }

    /** Cambia las misiones si toca. Devuelve true solo cuando empieza un periodo nuevo. */
    boolean update() {
        long now = System.currentTimeMillis();
        long current = now - (now % periodMillis());
        boolean newPeriod = current != start;
        boolean missing = !ids.stream().allMatch(registry.daily()::containsKey);
        // Si tras una recarga faltaban misiones y ahora hay suficientes, se completan.
        boolean incomplete = ids.size() < Math.min(2, count(Difficulty.NORMAL))
                + Math.min(1, count(Difficulty.MEDIA_DIFICIL));
        if (!newPeriod && !missing && !incomplete) {
            return false;
        }
        List<String> previous = ids;
        ids = new ArrayList<>();
        ids.addAll(pick(Difficulty.NORMAL, 2, previous));
        ids.addAll(pick(Difficulty.MEDIA_DIFICIL, 1, previous));
        start = current;
        save();
        return newPeriod;
    }

    private int count(Difficulty difficulty) {
        return (int) registry.daily().values().stream().filter(m -> m.difficulty() == difficulty).count();
    }

    /** Elige al azar, evitando las del periodo anterior si hay suficientes. */
    private List<String> pick(Difficulty difficulty, int amount, List<String> previous) {
        List<String> fresh = new ArrayList<>();
        List<String> used = new ArrayList<>();
        for (Mission mission : registry.daily().values()) {
            if (mission.difficulty() == difficulty) {
                (previous.contains(mission.id()) ? used : fresh).add(mission.id());
            }
        }
        Collections.shuffle(fresh);
        Collections.shuffle(used);
        fresh.addAll(used);
        if (fresh.size() < amount) {
            plugin.getLogger().warning("Faltan misiones diarias de dificultad " + difficulty.key());
        }
        return fresh.subList(0, Math.min(amount, fresh.size()));
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("inicio", start);
        yaml.set("misiones", ids);
        try {
            yaml.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "No se pudo guardar rotacion.yml", e);
        }
    }

    long id() {
        return start;
    }

    long millisLeft() {
        return Math.max(0, start + periodMillis() - System.currentTimeMillis());
    }

    List<Mission> missions() {
        return ids.stream().map(registry.daily()::get).filter(m -> m != null).toList();
    }
}
