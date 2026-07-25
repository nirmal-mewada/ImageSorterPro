package com.imagesorter.service;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.imagesorter.model.ConfigSettings;

import java.io.File;
import java.io.IOException;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

/**
 * Service for managing application configuration
 * Handles loading and saving configuration settings to JSON file
 */
public class ConfigService {

    private static final String PREF_KEY_CONFIG_PATH = "customConfigPath";
    private static final Preferences preferences = Preferences.userNodeForPackage(ConfigService.class);

    private static final String OLD_CONFIG_DIR = System.getProperty("user.dir");
    private static final String USER_HOME_CONFIG_DIR = System.getProperty("user.home") + File.separator + ".imagesorterpro";
    private static final String APPDATA_CONFIG_DIR = getAppDataDirectory();
    private static final String CONFIG_DIR = APPDATA_CONFIG_DIR;
    private static final String DEFAULT_CONFIG_FILE = "image_sort_config.json";
    private static final String POINTER_FILE = "config_pointer.txt";
    private static final String DEFAULT_CONFIG_PATH = CONFIG_DIR + File.separator + DEFAULT_CONFIG_FILE;
    private static final String POINTER_PATH = CONFIG_DIR + File.separator + POINTER_FILE;

    private static ConfigService instance;
    private ConfigSettings config;
    private ObjectMapper objectMapper;
    private String configPath;

    private static String getAppDataDirectory() {
        String appData = System.getenv("APPDATA");
        if (appData != null && !appData.trim().isEmpty()) {
            return appData + File.separator + "ImageSorterPro";
        }
        return System.getProperty("user.home") + File.separator + ".imagesorterpro";
    }

    private ConfigService() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.enable(SerializationFeature.INDENT_OUTPUT);
        this.objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

        createConfigDirectory();
        migrateOldConfig();
        resolveConfigPath();

        this.config = new ConfigSettings();
    }

    private void resolveConfigPath() {
        // 1. OS-level Preferences Registry (persists across Windows reinstalls/upgrades)
        try {
            String prefPath = preferences.get(PREF_KEY_CONFIG_PATH, null);
            if (prefPath != null && !prefPath.trim().isEmpty()) {
                File prefFile = new File(prefPath.trim());
                if (prefFile.exists()) {
                    configPath = prefFile.getAbsolutePath();
                    System.out.println("Resolved config path from Preferences: " + configPath);
                    return;
                }
            }
        } catch (Exception e) {
            System.err.println("Failed to read config path from Preferences: " + e.getMessage());
        }

        // 2. Check APPDATA pointer file (%APPDATA%\ImageSorterPro\config_pointer.txt)
        String appDataPointerPath = APPDATA_CONFIG_DIR + File.separator + POINTER_FILE;
        if (checkPointerFile(appDataPointerPath)) return;

        // 3. Check USER.HOME pointer file (~/.imagesorterpro/config_pointer.txt)
        String userHomePointerPath = USER_HOME_CONFIG_DIR + File.separator + POINTER_FILE;
        if (checkPointerFile(userHomePointerPath)) return;

        // 4. Check DEFAULT_CONFIG_FILE in APPDATA
        File appDataConfigFile = new File(APPDATA_CONFIG_DIR + File.separator + DEFAULT_CONFIG_FILE);
        if (appDataConfigFile.exists()) {
            configPath = appDataConfigFile.getAbsolutePath();
            return;
        }

        // 5. Check DEFAULT_CONFIG_FILE in USER.HOME
        File userHomeConfigFile = new File(USER_HOME_CONFIG_DIR + File.separator + DEFAULT_CONFIG_FILE);
        if (userHomeConfigFile.exists()) {
            configPath = userHomeConfigFile.getAbsolutePath();
            return;
        }

        configPath = DEFAULT_CONFIG_PATH;
    }

    private boolean checkPointerFile(String pointerPath) {
        File pointerFile = new File(pointerPath);
        if (pointerFile.exists()) {
            try {
                byte[] bytes = java.nio.file.Files.readAllBytes(pointerFile.toPath());
                String customPath = new String(bytes, java.nio.charset.StandardCharsets.UTF_8).trim();
                if (!customPath.isEmpty() && new File(customPath).exists()) {
                    configPath = customPath;
                    System.out.println("Resolved config path from pointer " + pointerPath + ": " + configPath);
                    return true;
                }
            } catch (IOException e) {
                System.err.println("Failed to read config pointer (" + pointerPath + "): " + e.getMessage());
            }
        }
        return false;
    }

    public void setConfigPath(String newPath) {
        if (newPath == null || newPath.trim().isEmpty()) {
            return;
        }

        String absPath = new File(newPath).getAbsolutePath();
        File newFile = new File(absPath);
        File parent = newFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        // Save to OS preferences (Windows Registry)
        try {
            preferences.put(PREF_KEY_CONFIG_PATH, absPath);
            preferences.flush();
        } catch (Exception e) {
            System.err.println("Failed to save config path to Preferences: " + e.getMessage());
        }

        // Save to APPDATA and USER.HOME pointer files
        writePointerFile(APPDATA_CONFIG_DIR + File.separator + POINTER_FILE, absPath);
        writePointerFile(USER_HOME_CONFIG_DIR + File.separator + POINTER_FILE, absPath);

        this.configPath = absPath;
        saveConfig();
    }

    private void writePointerFile(String pointerPath, String targetPath) {
        try {
            File pointerFile = new File(pointerPath);
            File parent = pointerFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            java.nio.file.Files.write(pointerFile.toPath(), targetPath.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.err.println("Failed to write config pointer to " + pointerPath + ": " + e.getMessage());
        }
    }

    public static synchronized ConfigService getInstance() {
        if (instance == null) {
            instance = new ConfigService();
        }
        return instance;
    }

    /**
     * Loads configuration from file
     */
    public void loadConfig() {
        File configFile = new File(configPath);
        System.out.println("Config Path: " + configPath);
        if (configFile.exists()) {
            try {
                config = objectMapper.readValue(configFile, ConfigSettings.class);
                System.out.println("Configuration loaded from: " + configPath);
            } catch (IOException e) {
                System.err.println("Failed to load configuration: " + e.getMessage());
                System.err.println("Using default configuration.");
                config = new ConfigSettings();
            }
        } else {
            System.out.println("Configuration file not found. Using defaults.");
            config = new ConfigSettings();
        }
    }

    /**
     * Loads a configuration from a specific path without setting it as active
     */
    public ConfigSettings loadConfigFromPath(String path) {
        File configFile = new File(path);
        if (configFile.exists()) {
            try {
                return objectMapper.readValue(configFile, ConfigSettings.class);
            } catch (IOException e) {
                System.err.println("Failed to load configuration from path: " + e.getMessage());
            }
        }
        return null;
    }

    /**
     * Saves configuration to file
     */
    public void saveConfig() {
        try {
            File configFile = new File(configPath);
            File parent = configFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            objectMapper.writeValue(configFile, config);
            System.out.println("Configuration saved to: " + configPath);

            // Persist active path to Registry & pointer files
            try {
                preferences.put(PREF_KEY_CONFIG_PATH, configFile.getAbsolutePath());
                preferences.flush();
            } catch (Exception e) {
                // ignore
            }
            writePointerFile(APPDATA_CONFIG_DIR + File.separator + POINTER_FILE, configFile.getAbsolutePath());
            writePointerFile(USER_HOME_CONFIG_DIR + File.separator + POINTER_FILE, configFile.getAbsolutePath());
        } catch (IOException e) {
            System.err.println("Failed to save configuration: " + e.getMessage());
        }
    }

    /**
     * Gets the current configuration
     */
    public ConfigSettings getConfig() {
        return config;
    }

    /**
     * Sets a new configuration (typically used for testing)
     */
    public void setConfig(ConfigSettings config) {
        this.config = config != null ? config : new ConfigSettings();
    }

    /**
     * Resets configuration to defaults
     */
    public void resetToDefaults() {
        config = new ConfigSettings();
        saveConfig();
    }

    /**
     * Gets the configuration file path
     */
    public String getConfigPath() {
        return configPath;
    }

    /**
     * Checks if configuration file exists
     */
    public boolean configFileExists() {
        return new File(configPath).exists();
    }

    /**
     * Creates the configuration directory if it doesn't exist
     */
    private void createConfigDirectory() {
        File appDataDir = new File(APPDATA_CONFIG_DIR);
        if (!appDataDir.exists()) {
            appDataDir.mkdirs();
        }
        File userHomeDir = new File(USER_HOME_CONFIG_DIR);
        if (!userHomeDir.exists()) {
            userHomeDir.mkdirs();
        }
    }

    /**
     * Migrates configuration file and pointer file from the old user.dir location
     * to the new APPDATA location.
     */
    private void migrateOldConfig() {
        File oldConfig = new File(OLD_CONFIG_DIR + File.separator + DEFAULT_CONFIG_FILE);
        File oldPointer = new File(OLD_CONFIG_DIR + File.separator + POINTER_FILE);
        File newDir = new File(APPDATA_CONFIG_DIR);

        // Migrate pointer file first if old exists but new doesn't
        if (oldPointer.exists()) {
            File newPointer = new File(APPDATA_CONFIG_DIR + File.separator + POINTER_FILE);
            if (!newPointer.exists()) {
                if (!newDir.exists()) {
                    newDir.mkdirs();
                }
                try {
                    java.nio.file.Files.copy(oldPointer.toPath(), newPointer.toPath());
                    System.out.println("Migrated configuration pointer from " + oldPointer.getAbsolutePath() + " to " + newPointer.getAbsolutePath());
                } catch (IOException e) {
                    System.err.println("Failed to migrate configuration pointer: " + e.getMessage());
                }
            }
        }

        // Migrate main configuration file if old exists but new doesn't
        if (oldConfig.exists()) {
            File newConfig = new File(DEFAULT_CONFIG_PATH);
            if (!newConfig.exists()) {
                if (!newDir.exists()) {
                    newDir.mkdirs();
                }
                try {
                    java.nio.file.Files.copy(oldConfig.toPath(), newConfig.toPath());
                    System.out.println("Migrated configuration file from " + oldConfig.getAbsolutePath() + " to " + newConfig.getAbsolutePath());
                } catch (IOException e) {
                    System.err.println("Failed to migrate configuration file: " + e.getMessage());
                }
            }
        }
    }

    /**
     * Backs up current configuration file
     */
    public boolean backupConfig() {
        File configFile = new File(configPath);
        if (!configFile.exists()) {
            return false;
        }

        String backupPath = configPath + ".backup." + System.currentTimeMillis();
        File backupFile = new File(backupPath);

        try {
            java.nio.file.Files.copy(configFile.toPath(), backupFile.toPath());
            System.out.println("Configuration backed up to: " + backupPath);
            return true;
        } catch (IOException e) {
            System.err.println("Failed to backup configuration: " + e.getMessage());
            return false;
        }
    }

    /**
     * Validates the current configuration
     */
    public boolean validateConfig() {
        if (config == null) {
            return false;
        }

        List<String> hotkeys = new ArrayList<>();
        for (int i = 1; i <= 9; i++) {
            hotkeys.add(String.valueOf(i));
        }
        for (char c = 'a'; c <= 'z'; c++) {
            hotkeys.add(String.valueOf(c));
        }

        // Check if at least one folder is configured
        for (String hotkey : hotkeys) {
            String folderPath = config.getFolderPath(hotkey);
            if (folderPath != null && !folderPath.trim().isEmpty()) {
                File folder = new File(folderPath);
                if (!folder.exists() || !folder.isDirectory()) {
                    System.err.println("Configured folder does not exist: " + folderPath);
                    return false;
                }
            }
        }

        return true;
    }
}
