package com.raisetimeline.config;

import org.apache.catalina.core.StandardHost;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Configuration;

/**
 * Tomcat の設定。
 * Tomcat が Spring に届く前に断ったエラーも、HTML ではなく { status, message } の JSON で返すよう、
 * エラーの画面を作る部品を JsonErrorReportValve にする（要件定義書 3.5）。
 */
@Configuration
public class TomcatConfig implements WebServerFactoryCustomizer<TomcatServletWebServerFactory> {

	@Override
	public void customize(TomcatServletWebServerFactory factory) {
		// Host（StandardHost）は、起動するときに、ここで決めたクラスでエラーの画面を作る部品を用意する。
		// この設定は、アプリ（context）を Host に入れたあと、起動する前に動く
		factory.addContextCustomizers(context -> {
			if (context.getParent() instanceof StandardHost host) {
				host.setErrorReportValveClass(JsonErrorReportValve.class.getName());
			}
		});
	}
}
