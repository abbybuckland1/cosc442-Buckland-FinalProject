package edu.towson.cosc442.halls7800.bench;

import edu.towson.cosc442.halls7800.engine.GameSession;
import edu.towson.cosc442.halls7800.gen.FixedFloorSource;

final class GameplayFixture {
    private static final long SESSION_SEED = 42L;

    private GameplayFixture() {
    }

    static GameSession newSession(String corridor) {
        String wall = "#".repeat(corridor.length());
        FixedFloorSource source = new FixedFloorSource().add("Benchmark floor", wall, corridor, wall);
        return new GameSession(SESSION_SEED, source, "Benchmark");
    }
}
