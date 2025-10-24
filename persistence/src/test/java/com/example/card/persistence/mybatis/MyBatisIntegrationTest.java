package com.example.card.persistence.mybatis;

import com.example.card.persistence.domain.CardDevice;
import com.example.card.persistence.domain.CardIp;
import com.example.card.persistence.domain.CardKey;
import com.example.card.persistence.domain.CardUseLog;
import com.example.card.persistence.domain.ProjectType;
import com.example.card.persistence.domain.enums.CardStatus;
import com.example.card.persistence.domain.enums.CardType;
import com.example.card.persistence.domain.enums.UsageOutcome;
import com.example.card.persistence.domain.value.CardStatusDetail;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.jdbc.ScriptRunner;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MyBatisIntegrationTest {

    private static SqlSessionFactory sqlSessionFactory;

    @BeforeAll
    static void setUp() throws Exception {
        Resources.setCharset(StandardCharsets.UTF_8);

        Properties properties = new Properties();
        properties.setProperty("driver", "org.h2.Driver");
        properties.setProperty("url", "jdbc:h2:mem:card_persistence;MODE=MYSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false");
        properties.setProperty("username", "sa");
        properties.setProperty("password", "");

        try (Reader configReader = Resources.getResourceAsReader("mybatis/mybatis-config.xml")) {
            sqlSessionFactory = new SqlSessionFactoryBuilder().build(configReader, properties);
        }

        DataSource dataSource = sqlSessionFactory.getConfiguration().getEnvironment().getDataSource();
        try (Connection connection = dataSource.getConnection()) {
            ScriptRunner runner = new ScriptRunner(connection);
            runner.setLogWriter(null);
            runner.setErrorLogWriter(null);
            try (Reader ddlReader = Resources.getResourceAsReader("db/ddl/schema.sql")) {
                runner.runScript(ddlReader);
            }
        }
    }

    @Test
    @DisplayName("MyBatis mappings allow round-trip persistence for card lifecycle")
    void shouldPersistAndRetrieveCardLifecycleGraph() {
        try (SqlSession session = sqlSessionFactory.openSession(true)) {
            ProjectTypeMapper projectTypeMapper = session.getMapper(ProjectTypeMapper.class);
            CardKeyMapper cardKeyMapper = session.getMapper(CardKeyMapper.class);
            CardDeviceMapper cardDeviceMapper = session.getMapper(CardDeviceMapper.class);
            CardIpMapper cardIpMapper = session.getMapper(CardIpMapper.class);
            CardUseLogMapper cardUseLogMapper = session.getMapper(CardUseLogMapper.class);

            ProjectType projectType = ProjectType.builder()
                    .code("AUTH_CORE")
                    .name("Authorization Core")
                    .description("Card authorization control plane")
                    .active(true)
                    .build();
            assertEquals(1, projectTypeMapper.insert(projectType));
            assertNotNull(projectType.getId());

            LocalDateTime now = LocalDateTime.now().withNano(0);
            CardStatusDetail activeStatus = CardStatusDetail.builder()
                    .status(CardStatus.ACTIVE)
                    .statusChangedAt(now)
                    .statusReason("Activated for integration test")
                    .build();

            CardKey cardKey = CardKey.builder()
                    .projectTypeId(projectType.getId())
                    .cardToken("CARD-0001")
                    .cardType(CardType.VIRTUAL)
                    .statusDetail(activeStatus)
                    .issuedAt(now)
                    .activatedAt(now)
                    .expiresAt(now.plusYears(1))
                    .build();
            assertEquals(1, cardKeyMapper.insert(cardKey));
            assertNotNull(cardKey.getId());

            List<CardKey> activeCards = cardKeyMapper.findActiveByProjectType(projectType.getId(), 10);
            assertEquals(1, activeCards.size());
            assertEquals(CardStatus.ACTIVE, activeCards.get(0).getStatusDetail().getStatus());

            CardStatusDetail suspendedStatus = CardStatusDetail.builder()
                    .status(CardStatus.SUSPENDED)
                    .statusChangedAt(now.plusHours(2))
                    .statusReason("Fraud rule triggered")
                    .build();
            assertEquals(1, cardKeyMapper.updateStatus(cardKey.getId(), suspendedStatus));

            CardKey updatedCardKey = cardKeyMapper.findById(cardKey.getId());
            assertEquals(CardStatus.SUSPENDED, updatedCardKey.getStatusDetail().getStatus());
            assertEquals("Fraud rule triggered", updatedCardKey.getStatusDetail().getStatusReason());

            activeCards = cardKeyMapper.findActiveByProjectType(projectType.getId(), 10);
            assertTrue(activeCards.isEmpty(), "Suspended card should not be returned as active");

            LocalDateTime future = now.plusDays(1);
            CardKey batchCardOne = CardKey.builder()
                    .projectTypeId(projectType.getId())
                    .cardToken("CARD-0002")
                    .cardType(CardType.PHYSICAL)
                    .statusDetail(CardStatusDetail.builder()
                            .status(CardStatus.ACTIVE)
                            .statusChangedAt(future)
                            .statusReason("Issued in batch")
                            .build())
                    .issuedAt(future)
                    .build();
            CardKey batchCardTwo = CardKey.builder()
                    .projectTypeId(projectType.getId())
                    .cardToken("CARD-0003")
                    .cardType(CardType.SINGLE_USE)
                    .statusDetail(CardStatusDetail.builder()
                            .status(CardStatus.ACTIVE)
                            .statusChangedAt(future.plusMinutes(5))
                            .statusReason("Issued in batch")
                            .build())
                    .issuedAt(future.plusMinutes(5))
                    .expiresAt(future.plusDays(7))
                    .build();
            List<CardKey> batch = List.of(batchCardOne, batchCardTwo);
            assertEquals(2, cardKeyMapper.batchInsert(batch));

            List<CardKey> activeBatchCards = cardKeyMapper.findActiveByProjectType(projectType.getId(), 10);
            assertEquals(2, activeBatchCards.size());
            CardKey persistedBatchCardOne = activeBatchCards.stream()
                    .filter(card -> "CARD-0002".equals(card.getCardToken()))
                    .findFirst()
                    .orElseThrow();
            CardKey persistedBatchCardTwo = activeBatchCards.stream()
                    .filter(card -> "CARD-0003".equals(card.getCardToken()))
                    .findFirst()
                    .orElseThrow();

            LocalDateTime later = now.plusHours(4);
            assertEquals(1, cardKeyMapper.markRevoked(cardKey.getId(), later));
            CardKey revokedCard = cardKeyMapper.findById(cardKey.getId());
            assertEquals(later, revokedCard.getRevokedAt());

            CardDevice device = CardDevice.builder()
                    .cardId(cardKey.getId())
                    .deviceIdentifier("device-123")
                    .deviceFingerprint("fp-123")
                    .trusted(true)
                    .registeredAt(now)
                    .lastVerifiedAt(now)
                    .build();
            assertEquals(1, cardDeviceMapper.insert(device));
            assertNotNull(device.getId());

            CardDevice fetchedDevice = cardDeviceMapper.findByCardAndIdentifier(cardKey.getId(), "device-123");
            assertNotNull(fetchedDevice);
            assertTrue(fetchedDevice.isTrusted());

            List<CardDevice> trustedDevices = cardDeviceMapper.findTrustedByCard(cardKey.getId());
            assertEquals(1, trustedDevices.size());

            LocalDateTime verification = now.plusHours(6);
            assertEquals(1, cardDeviceMapper.updateTrust(device.getId(), false, verification));
            CardDevice updatedDevice = cardDeviceMapper.findById(device.getId());
            assertFalse(updatedDevice.isTrusted());
            assertEquals(verification, updatedDevice.getLastVerifiedAt());

            CardIp cardIp = CardIp.builder()
                    .cardId(cardKey.getId())
                    .ipAddress("192.168.0.10")
                    .trusted(true)
                    .firstSeenAt(now)
                    .lastSeenAt(now)
                    .build();
            assertEquals(1, cardIpMapper.insert(cardIp));
            assertNotNull(cardIp.getId());

            List<CardIp> trustedIps = cardIpMapper.findTrustedByCard(cardKey.getId());
            assertEquals(1, trustedIps.size());

            LocalDateTime lastSeen = now.plusHours(8);
            assertEquals(1, cardIpMapper.updateLastSeen(cardIp.getId(), false, lastSeen));
            CardIp updatedIp = cardIpMapper.findById(cardIp.getId());
            assertFalse(updatedIp.isTrusted());
            assertEquals(lastSeen, updatedIp.getLastSeenAt());

            CardUseLog primaryLog = CardUseLog.builder()
                    .cardId(cardKey.getId())
                    .projectTypeId(projectType.getId())
                    .cardDeviceId(device.getId())
                    .ipAddress("192.168.0.10")
                    .outcome(UsageOutcome.DECLINED)
                    .resultCode("DECLINED_FRAUD")
                    .resultMessage("Declined by fraud engine")
                    .amount(new BigDecimal("10.50"))
                    .currency("USD")
                    .occurredAt(now.plusMinutes(30))
                    .createdAt(now.plusMinutes(30))
                    .build();
            assertEquals(1, cardUseLogMapper.insert(primaryLog));
            assertNotNull(primaryLog.getId());

            List<CardUseLog> batchLogs = new ArrayList<>();
            batchLogs.add(CardUseLog.builder()
                    .cardId(cardKey.getId())
                    .projectTypeId(projectType.getId())
                    .ipAddress("10.0.0.1")
                    .outcome(UsageOutcome.APPROVED)
                    .resultCode("OK")
                    .occurredAt(now.plusMinutes(60))
                    .createdAt(now.plusMinutes(60))
                    .build());
            batchLogs.add(CardUseLog.builder()
                    .cardId(persistedBatchCardTwo.getId())
                    .projectTypeId(projectType.getId())
                    .ipAddress("10.0.0.2")
                    .outcome(UsageOutcome.SOFT_DECLINE)
                    .resultCode("RATE_LIMIT")
                    .occurredAt(now.plusMinutes(90))
                    .createdAt(now.plusMinutes(90))
                    .build());
            assertEquals(2, cardUseLogMapper.batchInsert(batchLogs));

            List<CardUseLog> recentLogs = cardUseLogMapper.findRecentByCard(cardKey.getId(), 5);
            assertFalse(recentLogs.isEmpty());
            assertEquals(UsageOutcome.APPROVED, recentLogs.get(0).getOutcome());

            List<CardUseLog> projectLogs = cardUseLogMapper.findRecentByProjectType(projectType.getId(), 10);
            assertEquals(3, projectLogs.size());

            CardIp missingIp = cardIpMapper.findByCardAndAddress(cardKey.getId(), "203.0.113.1");
            assertNull(missingIp);
        }
    }
}
