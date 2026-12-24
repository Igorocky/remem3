package org.igye.remem3.app.spring;

import lombok.SneakyThrows;
import org.igye.remem3.app.CardUtils;
import org.igye.remem3.app.Settings;
import org.igye.remem3.app.Shell;
import org.igye.remem3.app.impl.CardUtilsImpl;
import org.igye.remem3.app.impl.SettingsImpl;
import org.igye.remem3.app.impl.ShellImpl;
import org.igye.remem3.utils.Utils;
import org.igye.remem3.utils.impl.UtilsImpl;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.PropertiesPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import tools.jackson.databind.ObjectMapper;

import java.io.File;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Properties;

@SpringBootApplication
public class SpringApp {

    static void main(String[] args) {
        if (args.length == 1 && "-s".equals(args[0])) {
            runShell();
        } else {
            SpringApplication.run(SpringApp.class, args);
        }
    }

    public static Shell createShell() {
        return createShell(false);
    }

    public static Shell createShell(boolean withHistoryFile) {
        Properties props = getAppProperties();
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addLast(new PropertiesPropertySource("appProps", props));
        AppProps appProps = Binder.get(env).bind("app", AppProps.class).get();
        Path appBaseDir = Path.of(Objects.requireNonNull(props.getProperty("app.base-dir")));
        Utils utils = new UtilsImpl(new ObjectMapper());
        Settings settings = SettingsImpl.load(appProps);
        CardUtils cardUtils = new CardUtilsImpl(utils, settings);
        ShellImpl sh = new ShellImpl(appBaseDir, utils, cardUtils);
        if (withHistoryFile) {
            sh.getReplConfig().setExprHistoryFile(new File(appBaseDir.toFile(), "spel_shel_history"));
        }
        return sh;
    }

    private static void runShell() {
        createShell(true).runRepl();
    }

    @SneakyThrows
    private static Properties getAppProperties() {
        String addPropsFilePath = System.getProperty("spring.config.additional-location");
        return PropertiesLoaderUtils.loadProperties(
            new FileSystemResource(addPropsFilePath == null ? "application.properties" : addPropsFilePath)
        );
    }
}