package de.timecraft;

import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.theme.Theme;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * @author Tim Stukenbröker
 */
@SpringBootApplication
@Theme("timecraft")
public class TimeCraftApplication implements AppShellConfigurator {

    public static void main(String[] args) {
        SpringApplication.run(TimeCraftApplication.class, args);
    }
}
