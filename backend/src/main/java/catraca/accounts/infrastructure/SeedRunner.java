package catraca.accounts.infrastructure;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import catraca.accounts.application.SeedAccounts;

/** Runs on every start, including the seed-only mode of CatracaApplication. */
@Component
class SeedRunner implements ApplicationRunner {

    private final SeedAccounts seedAccounts;

    SeedRunner(SeedAccounts seedAccounts) {
        this.seedAccounts = seedAccounts;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        seedAccounts.execute();
    }
}
