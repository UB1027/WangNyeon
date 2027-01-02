package com.wangnyeon.domain.system.controller;

import com.wangnyeon.domain.system.dto.HealthResponse;
import org.springframework.boot.health.actuate.endpoint.HealthDescriptor;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.actuate.endpoint.HttpCodeStatusMapper;
import org.springframework.boot.health.contributor.Status;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 운영에서는 Actuator가 관리 포트(8081)에만 열리므로, 앱 포트에서도 같은 프로브 결과를 볼 수 있게 한다.
// 판정은 Actuator의 liveness·readiness 그룹에 맡기고, 여기서는 상태만 꺼내 응답한다.
@RestController
@RequestMapping("/health")
public class SystemController {
    private static final String LIVENESS = "liveness";
    private static final String READINESS = "readiness";

    private final HealthEndpoint healthEndpoint;
    private final HttpCodeStatusMapper statusMapper;

    public SystemController(HealthEndpoint healthEndpoint, HttpCodeStatusMapper statusMapper) {
        this.healthEndpoint = healthEndpoint;
        this.statusMapper = statusMapper;
    }

    // 프로세스가 살아 있는지만 본다. DB가 끊겨도 재시작해서 나아지지 않으므로 DB는 보지 않는다.
    @GetMapping("/live")
    public ResponseEntity<HealthResponse> live() {
        return probe(LIVENESS);
    }

    // 요청을 받을 준비가 됐는지 본다. 모든 API가 DB를 쓰므로 readinessState와 DB를 함께 본다.
    @GetMapping("/ready")
    public ResponseEntity<HealthResponse> ready() {
        return probe(READINESS);
    }

    private ResponseEntity<HealthResponse> probe(String group) {
        HealthDescriptor health = healthEndpoint.healthForPath(group);
        // probes 설정이 빠져 그룹이 없으면 UP으로 착각하지 않도록 DOWN으로 본다.
        Status status = (health != null) ? health.getStatus() : Status.DOWN;
        return ResponseEntity.status(statusMapper.getStatusCode(status))
            .body(new HealthResponse(status.getCode()));
    }
}
