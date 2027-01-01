package catraca;

import java.util.List;

import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

@SpringBootApplication
public class CatracaApplication {

    private static final String SEED_ONLY = "--seed-only";

    public static void main(String[] args) {
        start(args);
    }

    /**
     * With {@code --seed-only} it runs the seed and ends, next to a server that may already be up. There is no web
     * application in that mode, so anything that must not run in it, such as scheduled work, goes in a configuration
     * with {@code @ConditionalOnWebApplication}.
     */
    static ConfigurableApplicationContext start(String... args) {
        boolean seedOnly = List.of(args).contains(SEED_ONLY);
        ConfigurableApplicationContext context = new SpringApplicationBuilder(CatracaApplication.class)
                .web(seedOnly ? WebApplicationType.NONE : WebApplicationType.SERVLET)
                .run(args);
        if (seedOnly) {
            context.close();
        }
        return context;
    }
}
