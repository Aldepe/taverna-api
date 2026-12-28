package io.github.aldepe.taverna.platform;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/** Serves the built web from a folder, so that the web and the API share one address. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty("taverna.web-root")
final class WebClientConfiguration implements WebMvcConfigurer {

    private static final CacheControl FOREVER =
            CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable();

    private final String root;

    WebClientConfiguration(@Value("${taverna.web-root}") Path root) {
        if (!Files.isRegularFile(root.resolve("index.html"))) {
            throw new IllegalStateException("The web is not in " + root + ": index.html is missing");
        }
        this.root = root.toUri().toString();
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/").setViewName("forward:/index.html");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Angular puts a hash of the content in these names, so a file with the same name never changes.
        registry.addResourceHandler("/*.js", "/*.css")
                .addResourceLocations(root)
                .setCacheControl(FOREVER);
        registry.addResourceHandler("/media/**")
                .addResourceLocations(root + "media/")
                .setCacheControl(FOREVER);
        registry.addResourceHandler("/**")
                .addResourceLocations(root)
                .setCacheControl(CacheControl.noCache())
                .resourceChain(true)
                .addResolver(new PageResolver());
    }

    /** Addresses such as /campaigns/3 only exist inside Angular, so they all get the page. */
    private static class PageResolver extends PathResourceResolver {

        @Override
        protected Resource getResource(String path, Resource location) throws IOException {
            Resource file = super.getResource(path, location);
            return file == null && isPage(path) ? super.getResource("index.html", location) : file;
        }

        private static boolean isPage(String path) {
            return !path.contains(".") && !path.startsWith("api/") && !path.startsWith("actuator/");
        }
    }
}
