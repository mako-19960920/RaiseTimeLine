package com.raisetimeline;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import org.slf4j.LoggerFactory;
import org.slf4j.event.KeyValuePair;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;

/**
 * ログの出来事を、そのまま受け取るテスト用の部品（Logback の Appender）。
 * 文字や JSON に直す前の出来事を受け取るので、レベル・文・key-value・そのときの MDC を、形に左右されずに確かめられる。
 * com.raisetimeline のロガーに付けるので、このアプリが出すログをすべて受け取る。使い終わったら close() で外す。
 */
public final class LogCapture extends AppenderBase<ILoggingEvent> implements AutoCloseable {

	private final List<ILoggingEvent> events = new CopyOnWriteArrayList<>();
	private volatile Consumer<ILoggingEvent> onAppend = event -> {
	};
	private final Logger logger;

	private LogCapture(String loggerName) {
		this.logger = (Logger) LoggerFactory.getLogger(loggerName);
		setContext(logger.getLoggerContext());
		start();
		logger.addAppender(this);
	}

	/** このアプリ（com.raisetimeline）のログを受け取り始める */
	public static LogCapture start(String loggerName) {
		return new LogCapture(loggerName);
	}

	public static LogCapture app() {
		return start("com.raisetimeline");
	}

	@Override
	protected void append(ILoggingEvent event) {
		// その時点の MDC・文・スレッド名を、出来事の中に写し取る（あとで MDC が空になっても、そのときの値を見られるように）
		event.prepareForDeferredProcessing();
		events.add(event);
		onAppend.accept(event);
	}

	@Override
	public void close() {
		logger.detachAppender(this);
		stop();
	}

	/**
	 * ログが出た瞬間に動かす処理を決める（例：その瞬間の DB の状態を、別の接続から読む）。
	 * Logback は、ここで起きた例外を飲み込むので、確かめたい値は外の変数に入れて、テストの本体で確かめる
	 */
	public void onAppend(Consumer<ILoggingEvent> action) {
		this.onAppend = action;
	}

	public List<ILoggingEvent> events() {
		return List.copyOf(events);
	}

	/** message の出来事。無ければテストを失敗させる */
	public ILoggingEvent event(String message) {
		return events.stream()
				.filter(event -> message.equals(event.getFormattedMessage()))
				.findFirst()
				.orElseThrow(() -> new AssertionError("「" + message + "」のログがありません。あったログ：" + messages()));
	}

	public List<String> messages() {
		return events.stream().map(ILoggingEvent::getFormattedMessage).toList();
	}

	public void clear() {
		events.clear();
	}

	/** 出来事に付けた key-value の値。無ければ null */
	public static Object value(ILoggingEvent event, String key) {
		List<KeyValuePair> pairs = event.getKeyValuePairs();
		if (pairs == null) {
			return null;
		}
		return pairs.stream().filter(pair -> pair.key.equals(key)).map(pair -> pair.value).findFirst().orElse(null);
	}

	/** 出来事が起きたときの MDC の値。無ければ null */
	public static String mdc(ILoggingEvent event, String key) {
		Map<String, String> mdc = event.getMDCPropertyMap();
		return mdc == null ? null : mdc.get(key);
	}

	/** 出来事の文・key-value・MDC を、すべてつなげた文字（機密情報が無いかを探すため） */
	public String everything() {
		StringBuilder text = new StringBuilder();
		for (ILoggingEvent event : events) {
			text.append(event.getFormattedMessage()).append('\n');
			if (event.getKeyValuePairs() != null) {
				event.getKeyValuePairs().forEach(pair -> text.append(pair.key).append('=')
						.append(Objects.toString(pair.value)).append('\n'));
			}
			text.append(event.getMDCPropertyMap()).append('\n');
			if (event.getThrowableProxy() != null) {
				text.append(event.getThrowableProxy().getMessage()).append('\n');
			}
		}
		return text.toString();
	}
}
