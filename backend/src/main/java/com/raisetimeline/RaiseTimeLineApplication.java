package com.raisetimeline;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

/**
 * RaiseTimeLine の API を起動するクラス。
 * 起動は start-servers スキルで行う（ポート 8081）。
 * UserDetailsServiceAutoConfiguration は、仮のユーザーとパスワードを作ってログに出す設定。ログインは自分で作った JWT で行い、使わないので外す。
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class RaiseTimeLineApplication {

	public static void main(String[] args) {
		SpringApplication.run(RaiseTimeLineApplication.class, args);
	}
}
