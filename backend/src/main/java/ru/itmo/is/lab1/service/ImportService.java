package ru.itmo.is.lab1.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ru.itmo.is.lab1.dto.ImportHistoryDTO;
import ru.itmo.is.lab1.dto.ImportResultDTO;
import ru.itmo.is.lab1.dto.PageResponse;
import ru.itmo.is.lab1.dto.WorkerDTO;
import ru.itmo.is.lab1.entity.*;
import ru.itmo.is.lab1.repository.ImportHistoryRepository;
import ru.itmo.is.lab1.repository.OrganizationRepository;
import ru.itmo.is.lab1.repository.UserRepository;
import ru.itmo.is.lab1.repository.WorkerRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ImportService {

    private final ImportHistoryRepository importHistoryRepository;
    private final WorkerRepository workerRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final MapperService mapperService;
    private final WorkerValidationService validationService;
    private final SimpMessagingTemplate messagingTemplate;

    @PersistenceContext
    private EntityManager entityManager;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public ImportResultDTO importWorkers(MultipartFile file, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("Пользователь не найден"));

        ImportHistory importHistory = new ImportHistory();
        importHistory.setUser(user);
        importHistory.setStatus(ImportStatus.IN_PROGRESS);
        importHistory.setFileName(file.getOriginalFilename());
        importHistory = importHistoryRepository.save(importHistory);

        try {
            // Парсинг JSON файла
            List<WorkerDTO> workerDTOs = objectMapper.readValue(
                    file.getInputStream(),
                    new TypeReference<List<WorkerDTO>>() {}
            );

            if (workerDTOs.isEmpty()) {
                throw new RuntimeException("Файл не содержит записей для импорта");
            }

            List<Worker> savedWorkers = new ArrayList<>();

            for (int i = 0; i < workerDTOs.size(); i++) {
                final int rowNumber = i + 1;
                WorkerDTO dto = workerDTOs.get(i);
                
                // Валидация бизнес-правил
                validationService.validateWorkerForImport(dto, rowNumber);

                Worker worker = mapperService.toEntity(dto);
                worker.setId(null);

                // Обработка существующей организации
                if (worker.getOrganization() != null && worker.getOrganization().getId() != null) {
                    Organization existingOrg = organizationRepository.findById(worker.getOrganization().getId())
                            .orElseThrow(() -> new RuntimeException(
                                    "Строка " + rowNumber + ": Организация с ID " + worker.getOrganization().getId() + " не найдена"));
                    worker.setOrganization(existingOrg);
                }

                savedWorkers.add(workerRepository.save(worker));
            }

            // Обновляем статус импорта
            importHistory.setStatus(ImportStatus.SUCCESS);
            importHistory.setAddedCount(savedWorkers.size());
            importHistoryRepository.save(importHistory);

            // Отправляем уведомления через WebSocket
            savedWorkers.forEach(worker -> {
                WorkerDTO result = mapperService.toDTO(worker);
                messagingTemplate.convertAndSend("/topic/workers/created", result);
            });

            List<WorkerDTO> resultDTOs = savedWorkers.stream()
                    .map(mapperService::toDTO)
                    .collect(Collectors.toList());

            return new ImportResultDTO(
                    importHistory.getId(),
                    ImportStatus.SUCCESS,
                    savedWorkers.size(),
                    null,
                    resultDTOs
            );

        } catch (Exception e) {
            log.error("Ошибка импорта: ", e);
            
            importHistory.setStatus(ImportStatus.FAILED);
            importHistory.setErrorMessage(e.getMessage());
            importHistory.setAddedCount(0);
            importHistoryRepository.save(importHistory);

            // Откат транзакции произойдет автоматически
            throw new RuntimeException("Ошибка импорта: " + e.getMessage(), e);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<ImportHistoryDTO> getImportHistory(Long userId, boolean isAdmin, Pageable pageable) {
        Page<ImportHistory> page;
        
        if (isAdmin) {
            page = importHistoryRepository.findAll(pageable);
        } else {
            page = importHistoryRepository.findByUserId(userId, pageable);
        }

        List<ImportHistoryDTO> content = page.getContent().stream()
                .map(this::toDTO)
                .collect(Collectors.toList());

        PageResponse<ImportHistoryDTO> response = new PageResponse<>();
        response.setContent(content);
        response.setPageNumber(page.getNumber());
        response.setPageSize(page.getSize());
        response.setTotalElements(page.getTotalElements());
        response.setTotalPages(page.getTotalPages());
        response.setLast(page.isLast());
        response.setFirst(page.isFirst());

        return response;
    }

    private ImportHistoryDTO toDTO(ImportHistory history) {
        ImportHistoryDTO dto = new ImportHistoryDTO();
        dto.setId(history.getId());
        dto.setStatus(history.getStatus());
        dto.setUsername(history.getUser().getUsername());
        dto.setUserId(history.getUser().getId());
        dto.setAddedCount(history.getAddedCount());
        dto.setTimestamp(history.getTimestamp());
        dto.setErrorMessage(history.getErrorMessage());
        dto.setFileName(history.getFileName());
        return dto;
    }
}

