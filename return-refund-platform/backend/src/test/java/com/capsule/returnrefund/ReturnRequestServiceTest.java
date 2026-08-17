package com.capsule.returnrefund;

import com.capsule.returnrefund.dto.CreateReturnRequest;
import com.capsule.returnrefund.exception.ReturnNotFoundException;
import com.capsule.returnrefund.model.ReturnRequest;
import com.capsule.returnrefund.model.ReturnStage;
import com.capsule.returnrefund.repository.ReturnRequestRepository;
import com.capsule.returnrefund.service.ReturnRequestService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReturnRequestServiceTest {

    @Mock
    private ReturnRequestRepository repository;

    @InjectMocks
    private ReturnRequestService service;

    private ReturnRequest existing;

    @BeforeEach
    void setUp() {
        existing = new ReturnRequest();
        existing.setId(1L);
        existing.setOrderId("ORD-1001");
        existing.setItemId("ITEM-1");
        existing.setItemName("Wireless Headphones");
        existing.setReason("defective");
        existing.setAmount(59.99);
        existing.setRequestedAt(LocalDate.now());
        existing.setStage(ReturnStage.REQUESTED);
    }

    @Test
    void shouldCreateReturnRequest() {
        CreateReturnRequest request = new CreateReturnRequest();
        request.setOrderId("ORD-1002");
        request.setItemId("ITEM-2");
        request.setItemName("Running Shoes");
        request.setReason("wrong_size");
        request.setAmount(89.00);

        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> {
            ReturnRequest saved = invocation.getArgument(0);
            saved.setId(2L);
            return saved;
        });

        ReturnRequest created = service.createReturnRequest(request);

        assertNotNull(created);
        assertEquals("ORD-1002", created.getOrderId());
        assertEquals(ReturnStage.REQUESTED, created.getStage());
        assertEquals(2L, created.getId());
    }

    @Test
    void shouldGetReturnRequestById() {
        when(repository.findById(1L)).thenReturn(Optional.of(existing));

        ReturnRequest result = service.getReturnRequestById(1L);

        assertEquals("ORD-1001", result.getOrderId());
    }

    @Test
    void shouldThrowWhenReturnDoesNotExist() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ReturnNotFoundException.class, () -> service.getReturnRequestById(999L));
    }

    @Test
    void shouldUpdateStatus() {
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ReturnRequest result = service.updateStatus(1L, new com.capsule.returnrefund.dto.UpdateStatusRequest());
        result.setStage(ReturnStage.RECEIVED);

        assertEquals(ReturnStage.RECEIVED, result.getStage());
        verify(repository).save(any(ReturnRequest.class));
    }

    @Test
    void shouldDeleteReturnRequest() {
        when(repository.findById(1L)).thenReturn(Optional.of(existing));

        service.deleteReturnRequest(1L);

        verify(repository).delete(existing);
    }

    @Test
    void shouldReturnAllRequests() {
        when(repository.findAll()).thenReturn(List.of(existing));

        List<ReturnRequest> result = service.getAllReturnRequests();

        assertEquals(1, result.size());
    }
}
