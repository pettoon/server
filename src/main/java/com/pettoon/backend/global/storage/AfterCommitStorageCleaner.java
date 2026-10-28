package com.pettoon.backend.global.storage;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * DB 삭제가 커밋된 뒤에 S3 파일을 지운다. 롤백되면 지우지 않는다.
 * 파일 삭제가 실패해도 DB는 되돌리지 않고 로그만 남긴다. (남은 파일은 나중에 정리)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AfterCommitStorageCleaner {

    private final StorageService storageService;

    /** 진행 중인 트랜잭션이 있으면 커밋 뒤에, 없으면 바로 지운다. 비었거나 중복인 키는 건너뛴다. */
    public void deleteAfterCommit(Collection<String> keys) {
        Set<String> targets = new LinkedHashSet<>();
        for (String key : keys) {
            if (key != null && !key.isBlank()) {
                targets.add(key);
            }
        }
        if (targets.isEmpty()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    deleteAll(targets);
                }
            });
        } else {
            deleteAll(targets);
        }
    }

    private void deleteAll(Set<String> keys) {
        for (String key : keys) {
            try {
                storageService.delete(key);
            } catch (RuntimeException e) {
                log.warn("파일 정리 실패 key={}", key);
            }
        }
    }
}
