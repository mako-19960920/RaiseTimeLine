package com.raisetimeline;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Java の Mapper のメソッドと、XML（src/main/resources/mapper/）の SQL が、1対1でそろっているかのテスト。
 * 名前を書きまちがえても、コンパイルでは分からず、そのメソッドを呼んだときに初めてエラーになるため、ここで見つける。
 */
@SpringBootTest
@Import({ TestcontainersConfiguration.class, TestUsers.class })
@ActiveProfiles("test")
class MapperXmlTest {

	@Autowired
	private SqlSessionFactory sqlSessionFactory;

	@Test
	void MapperのメソッドとXMLのSQLは1対1でそろっている() {
		Configuration configuration = sqlSessionFactory.getConfiguration();
		Set<String> methods = configuration.getMapperRegistry().getMappers().stream()
				.flatMap(mapper -> Arrays.stream(mapper.getDeclaredMethods())
						.map(method -> mapper.getName() + "." + method.getName()))
				.collect(Collectors.toCollection(TreeSet::new));
		// MyBatis は、同じ SQL を短い名前（findById など）でも覚えているので、パッケージ名の付いたものだけを比べる
		List<String> sqlIds = configuration.getMappedStatementNames().stream().filter(id -> id.contains(".")).toList();

		assertThat(methods).isNotEmpty();
		assertThat(sqlIds).containsExactlyInAnyOrderElementsOf(methods);
	}
}
