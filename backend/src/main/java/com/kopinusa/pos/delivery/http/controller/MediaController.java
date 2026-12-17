package com.kopinusa.pos.delivery.http.controller;

import com.kopinusa.pos.usecase.master.MenuImageStorageUseCase;
import com.kopinusa.pos.usecase.master.MenuImageStorageUseCase.LoadedMenuImage;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/v1/uploads/menu")
public class MediaController {

    private final MenuImageStorageUseCase menuImageStorageUseCase;

    public MediaController(MenuImageStorageUseCase menuImageStorageUseCase) {
        this.menuImageStorageUseCase = menuImageStorageUseCase;
    }

    @GetMapping("/{filename:.+}")
    public ResponseEntity<Resource> getMenuImage(@PathVariable String filename) {
        LoadedMenuImage loaded = menuImageStorageUseCase.loadMenuImage(filename);
        return ResponseEntity.ok()
                .contentType(loaded.mediaType())
                .cacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePublic())
                .body(loaded.resource());
    }
}
