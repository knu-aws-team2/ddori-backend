package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageResponse;

@ExtendWith(MockitoExtension.class)
class SqsReminderPollerTest {

    private static final String QUEUE_URL = "https://sqs.ap-northeast-2.amazonaws.com/000000000000/reminder";

    @Mock
    SqsClient sqsClient;

    @Mock
    SqsReminderHandler handler;

    SqsReminderPoller poller;

    @BeforeEach
    void setUp() {
        var properties = new ReminderProperties(
                "eventbridge", null, null, null, QUEUE_URL, "arn", "role", null, Duration.ofSeconds(20), 10);
        poller = new SqsReminderPoller(sqsClient, handler, properties);
    }

    @Test
    void 설정한_큐를_롱_폴링으로_받는다() {
        receive();

        poller.pollOnce();

        ArgumentCaptor<ReceiveMessageRequest> captor = ArgumentCaptor.forClass(ReceiveMessageRequest.class);
        verify(sqsClient).receiveMessage(captor.capture());
        assertThat(captor.getValue().queueUrl()).isEqualTo(QUEUE_URL);
        assertThat(captor.getValue().waitTimeSeconds()).isEqualTo(20);
        assertThat(captor.getValue().maxNumberOfMessages()).isEqualTo(10);
    }

    @Test
    void 처리를_마친_메시지는_지운다() {
        receive(message("ok1"), message("ok2"));

        poller.pollOnce();

        ArgumentCaptor<DeleteMessageRequest> captor = ArgumentCaptor.forClass(DeleteMessageRequest.class);
        verify(sqsClient, times(2)).deleteMessage(captor.capture());
        assertThat(captor.getAllValues()).extracting(DeleteMessageRequest::receiptHandle)
                .containsExactly("receipt-ok1", "receipt-ok2");
        assertThat(captor.getValue().queueUrl()).isEqualTo(QUEUE_URL);
    }

    @Test
    void 처리_중_예외가_나면_지우지_않고_다음_메시지로_넘어간다() {
        receive(message("fail"), message("ok"));
        doThrow(new IllegalStateException("db down")).when(handler).handle("fail", "body-fail");

        poller.pollOnce();

        ArgumentCaptor<DeleteMessageRequest> captor = ArgumentCaptor.forClass(DeleteMessageRequest.class);
        verify(sqsClient).deleteMessage(captor.capture());
        assertThat(captor.getValue().receiptHandle()).isEqualTo("receipt-ok");
    }

    @Test
    void 받은_메시지가_없으면_아무것도_하지_않는다() {
        receive();

        poller.pollOnce();

        verify(handler, never()).handle(any(), any());
        verify(sqsClient, never()).deleteMessage(any(DeleteMessageRequest.class));
    }

    private void receive(Message... messages) {
        given(sqsClient.receiveMessage(any(ReceiveMessageRequest.class)))
                .willReturn(ReceiveMessageResponse.builder().messages(messages).build());
    }

    private Message message(String id) {
        return Message.builder().messageId(id).body("body-" + id).receiptHandle("receipt-" + id).build();
    }
}
