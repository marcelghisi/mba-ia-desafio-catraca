package catraca.platform;

import java.io.IOException;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/** Serves the compiled Angular app; its own routes exist only in the browser, so they all get index.html. */
@Configuration
@ConditionalOnWebApplication
public class SpaConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new IndexFallbackResolver());
    }

    private static final class IndexFallbackResolver extends PathResourceResolver {

        @Override
        protected Resource getResource(String path, Resource location) throws IOException {
            Resource file = super.getResource(path, location);
            if (file != null || isServerPath(path)) {
                return file;
            }
            return super.getResource("index.html", location);
        }

        private static boolean isServerPath(String path) {
            return (path + "/").startsWith("api/") || (path + "/").startsWith("actuator/");
        }
    }
}
