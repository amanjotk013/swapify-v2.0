package com.swapify.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;

// Configures web MVC settings such as static resource serving.
// Serves uploaded avatar photos from the local /uploads folder so they match Node.js.
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    // Registers resource handlers to serve frontend assets and uploaded files.
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Ensure the local uploads directory exists
        File uploadFolder = new File("uploads");
        if (!uploadFolder.exists()) {
            uploadFolder.mkdirs();
        }

        // Map URL /uploads/** to the physical folder ./uploads/ on disk
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:./uploads/", "file:../backend/uploads/")
                .setCachePeriod(0)
                .setCacheControl(CacheControl.noCache().mustRevalidate().noStore());

        // Map root URLs to frontend directory (when running from backend/ or root) and classpath static resources
        registry.addResourceHandler("/**")
                .addResourceLocations("file:../frontend/", "file:./frontend/", "classpath:/static/")
                .setCachePeriod(0)
                .setCacheControl(CacheControl.noCache().mustRevalidate().noStore());
    }
}
