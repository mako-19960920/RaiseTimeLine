package com.raisetimeline.config;

import java.nio.file.Path;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.raisetimeline.common.storage.LocalImageStorage;

/**
 * 保存した画像を、http://localhost:8081/images/... で読めるようにする設定。
 * S3 に移したあとは、画像は CloudFront から届けるので、この設定は要らなくなる。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

	private final String location;

	public WebConfig(@Value("${app.image.upload-dir}") Path uploadDir) {
		// フォルダを表すには、最後の / が必要（フォルダがまだ無いときは、toUri() が付けないことがある）
		String uri = uploadDir.toAbsolutePath().normalize().toUri().toString();
		this.location = uri.endsWith("/") ? uri : uri + "/";
	}

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		registry.addResourceHandler(LocalImageStorage.URL_PREFIX + "**").addResourceLocations(location);
	}
}
