package com.raisetimeline;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;

import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Signature;
import org.springframework.boot.test.context.TestComponent;

/**
 * MyBatis が DB に送った SQL を記録する、テスト用の部品。N+1 問題（一覧の件数だけ SQL が増えること）が起きていないかを確かめるのに使う。
 * Interceptor を Bean にすると、MyBatis が SQL を準備するたびに intercept を呼ぶ。テストの準備で使う JdbcTemplate の SQL は数えない。
 */
@TestComponent
@Intercepts(@Signature(type = StatementHandler.class, method = "prepare", args = { Connection.class, Integer.class }))
public class SqlCounter implements Interceptor {

	private final List<String> statements = new ArrayList<>();

	@Override
	public Object intercept(Invocation invocation) throws Throwable {
		statements.add(((StatementHandler) invocation.getTarget()).getBoundSql().getSql());
		return invocation.proceed();
	}

	/** 記録を消して、0回から数え直す */
	public void reset() {
		statements.clear();
	}

	/** 送った SQL。件数が期待と違ったときに、どの SQL が増えたのかが分かるよう、中身も返す */
	public List<String> statements() {
		return List.copyOf(statements);
	}
}
