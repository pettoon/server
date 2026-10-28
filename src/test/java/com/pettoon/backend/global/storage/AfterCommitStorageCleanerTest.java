package com.pettoon.backend.global.storage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Arrays;
import java.util.List;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class AfterCommitStorageCleanerTest {

    @Mock
    private StorageService storageService;

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void 트랜잭션_안에서는_커밋_뒤에만_지운다() {
        TransactionSynchronizationManager.initSynchronization();
        AfterCommitStorageCleaner cleaner = new AfterCommitStorageCleaner(storageService);

        cleaner.deleteAfterCommit(List.of("dev/a.png", "dev/b.png"));

        verifyNoInteractions(storageService);   // 아직 커밋 전
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(storageService).delete("dev/a.png");
        verify(storageService).delete("dev/b.png");
    }

    @Test
    void 롤백되면_지우지_않는다() {
        TransactionSynchronizationManager.initSynchronization();
        AfterCommitStorageCleaner cleaner = new AfterCommitStorageCleaner(storageService);

        cleaner.deleteAfterCommit(List.of("dev/a.png"));
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verifyNoInteractions(storageService);
    }

    @Test
    void 트랜잭션이_없으면_바로_지운다() {
        new AfterCommitStorageCleaner(storageService).deleteAfterCommit(List.of("dev/a.png"));

        verify(storageService).delete("dev/a.png");
    }

    @Test
    void 비었거나_중복인_키는_건너뛴다() {
        new AfterCommitStorageCleaner(storageService)
                .deleteAfterCommit(Arrays.asList("dev/a.png", null, "", "  ", "dev/a.png"));

        verify(storageService).delete("dev/a.png");
        verify(storageService, never()).delete("");
    }

    @Test
    void 하나가_실패해도_나머지는_계속_지운다() {
        doThrow(new RuntimeException("denied")).when(storageService).delete("dev/a.png");

        new AfterCommitStorageCleaner(storageService).deleteAfterCommit(List.of("dev/a.png", "dev/b.png"));

        verify(storageService).delete("dev/b.png");
    }
}
