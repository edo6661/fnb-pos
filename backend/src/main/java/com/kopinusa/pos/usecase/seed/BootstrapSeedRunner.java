package com.kopinusa.pos.usecase.seed;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class BootstrapSeedRunner implements ApplicationRunner {

    private final DemoSeedUseCase demoSeedUseCase;

    public BootstrapSeedRunner(DemoSeedUseCase demoSeedUseCase) {
        this.demoSeedUseCase = demoSeedUseCase;
    }

    @Override
    public void run(ApplicationArguments args) {
        demoSeedUseCase.seedIfEmpty();
    }
}
