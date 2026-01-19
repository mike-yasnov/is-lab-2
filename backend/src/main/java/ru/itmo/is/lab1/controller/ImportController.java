package ru.itmo.is.lab1.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.itmo.is.lab1.dto.ImportHistoryDTO;
import ru.itmo.is.lab1.dto.ImportResultDTO;
import ru.itmo.is.lab1.dto.PageResponse;
import ru.itmo.is.lab1.entity.Role;
import ru.itmo.is.lab1.security.CustomUserDetails;
import ru.itmo.is.lab1.service.ImportService;

@RestController
@RequestMapping("/api/import")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ImportController {

    private final ImportService importService;

    @PostMapping("/workers")
    public ResponseEntity<ImportResultDTO> importWorkers(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        if (file.isEmpty()) {
            throw new RuntimeException("Файл не может быть пустым");
        }

        String contentType = file.getContentType();
        if (contentType == null || !contentType.equals("application/json")) {
            // Также разрешаем файлы с расширением .json
            String filename = file.getOriginalFilename();
            if (filename == null || !filename.toLowerCase().endsWith(".json")) {
                throw new RuntimeException("Поддерживается только JSON формат файла");
            }
        }

        ImportResultDTO result = importService.importWorkers(file, userDetails.getUserId());
        return ResponseEntity.ok(result);
    }

    @GetMapping("/history")
    public ResponseEntity<PageResponse<ImportHistoryDTO>> getImportHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "timestamp"));
        boolean isAdmin = userDetails.getUser().getRole() == Role.ADMIN;
        
        PageResponse<ImportHistoryDTO> response = importService.getImportHistory(
                userDetails.getUserId(),
                isAdmin,
                pageable
        );
        
        return ResponseEntity.ok(response);
    }
}

