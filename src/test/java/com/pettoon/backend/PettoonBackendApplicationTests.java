package com.pettoon.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

// 테스트는 항상 인메모리 H2로 실행합니다. (local 프로파일이 RDS를 가리켜도 테스트가 공유 DB를 건드리지 않음)
@ActiveProfiles("test")
@SpringBootTest
class PettoonBackendApplicationTests {

	@Test
	void contextLoads() {
	}

}
