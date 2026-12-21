package ru.terracraft.daynightcycle.update;

import com.github.ezplugins.updater.UpdateChecker;
import com.github.ezplugins.updater.UpdateResult;
import ru.terracraft.daynightcycle.DayNightCyclePlugin;

/**
 * Проверка обновлений через GitHub Releases.
 * Асинхронно, не блокирует запуск сервера.
 */
public final class DncUpdateChecker {

    private static final String GITHUB_OWNER = "luci4ka";
    private static final String GITHUB_REPO = "DayNightCycle";

    private final DayNightCyclePlugin plugin;

    public DncUpdateChecker(DayNightCyclePlugin plugin) {
        this.plugin = plugin;
    }

    public void check() {
        try {
            String currentVersion = plugin.getPluginMeta().getVersion();
            UpdateChecker checker = UpdateChecker.builder(GITHUB_OWNER, GITHUB_REPO, currentVersion).build();

            checker.checkNowAsync()
                    .thenAccept(this::handleResult)
                    .exceptionally(ex -> {
                        plugin.getLogger().warning("Не удалось проверить обновления: " + ex.getMessage());
                        return null;
                    });
        } catch (Exception e) {
            plugin.getLogger().warning("Проверка обновлений недоступна: " + e.getMessage());
        }
    }

    private void handleResult(UpdateResult result) {
        if (result.hasError()) {
            plugin.getLogger().warning("Не удалось проверить обновления: "
                    + result.getError().orElseThrow().getMessage());
            return;
        }

        String currentVersion = plugin.getPluginMeta().getVersion();
        if (!result.isUpdateAvailable()) {
            plugin.getLogger().info("DayNightCycle: обновлений нет (v" + currentVersion + ")");
            return;
        }

        plugin.getLogger().info("Доступна новая версия DayNightCycle: "
                + currentVersion + " → " + result.getLatestVersion().orElse("unknown"));
        plugin.getLogger().info("Скачать: " + result.getReleaseUrl().orElse("n/a"));
    }
}
