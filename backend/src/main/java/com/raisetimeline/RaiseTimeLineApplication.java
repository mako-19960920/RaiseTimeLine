package com.raisetimeline;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * RaiseTimeLine の API を起動するクラス。
 * 起動は start-servers スキルで行う（ポート 8081）。
 */
@SpringBootApplication
public class RaiseTimeLineApplication {

	public static void main(String[] args) {
		SpringApplication.run(RaiseTimeLineApplication.class, args);
	}
}
