package br.com.assinaturas.service;

import br.com.assinaturas.scheduler.SubscriptionRenewalScheduler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SchedulerServiceTest {

    @Mock
    private SubscriptionRenewalScheduler subscriptionRenewalScheduler;

    @InjectMocks
    private SchedulerService schedulerService;

    @Test
    void shouldTriggerRenewalProcess() {
        doNothing().when(subscriptionRenewalScheduler).processExpiredSubscriptions();

        schedulerService.triggerRenewalProcess();

        verify(subscriptionRenewalScheduler, times(1)).processExpiredSubscriptions();
    }

    @Test
    void shouldThrowExceptionWhenTriggeringRenewalProcess() {
        doThrow(new RuntimeException("Erro ao processar"))
                .when(subscriptionRenewalScheduler)
                .processExpiredSubscriptions();

        assertThrows(RuntimeException.class, () -> schedulerService.triggerRenewalProcess());

        verify(subscriptionRenewalScheduler, times(1)).processExpiredSubscriptions();
    }
}
