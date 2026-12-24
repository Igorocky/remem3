package org.igye.remem3.app.controllers.cardexplorer;

import org.igye.remem3.app.state.StateLookup;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;

@Configuration
@ComponentScan(
    basePackages = "org.igye.remem3",
    useDefaultFilters = false,
    includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {
        CardExplorerConstructor.class,
        CardExplorerUpdater.class,
        CardExplorerRenderer.class,
    })
)
public class CardExplorerConfig {
    @Autowired
    private ApplicationContext ctx;

    @EventListener(ContextRefreshedEvent.class)
    public void handleContextRefresh() {
        ctx.getBean(CardExplorerConstructor.class).setStateLookup(ctx.getBean(StateLookup.class));
    }
}
