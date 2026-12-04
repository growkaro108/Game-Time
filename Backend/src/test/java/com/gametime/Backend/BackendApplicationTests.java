package com.gametime.Backend;

import com.gametime.Backend.config.CacheNames;
import com.gametime.Backend.entity.Tournament;
import com.gametime.Backend.entity.Tournament.TournamentStatus;
import com.gametime.Backend.repository.TournamentRepository;
import com.gametime.Backend.service.TournamentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

@SpringBootTest
class BackendApplicationTests {

	@Autowired
	private TournamentService tournamentService;

	@Autowired
	private CacheManager cacheManager;

	@Autowired
	private TournamentRepository tournamentRepository;

	@Test
	void contextLoads() {
	}

	@Test
	void tournamentCatalogResponsesRoundTripThroughRedisCache() {
		Cache cache = cacheManager.getCache(CacheNames.TOURNAMENT_READS);
		Cache questionsCache = cacheManager.getCache(CacheNames.PUBLIC_TOURNAMENT_QUESTIONS);
		assertNotNull(cache);
		assertNotNull(questionsCache);
		cache.clear();
		questionsCache.clear();

		Tournament tournament = tournamentRepository.save(Tournament.builder()
				.title("Redis Cache Lifecycle " + System.nanoTime())
				.category("Test")
				.status(TournamentStatus.SCHEDULED)
				.maxPlayers(10)
				.prizePool(BigDecimal.valueOf(100))
				.startsAt(LocalDateTime.now().plusDays(1))
				.build());
		try {
			var databaseRows = tournamentService.getAllTournaments();
			assertNotNull(cache.get("all"));
			assertEquals(databaseRows, tournamentService.getAllTournaments());
			assertEquals(TournamentStatus.SCHEDULED,
					tournamentService.getTournamentById(tournament.getId()).status());
			var startedTournament = tournamentService.startTournament(tournament.getId());
			assertEquals(TournamentStatus.LIVE, startedTournament.status());
			assertEquals(TournamentStatus.LIVE, tournamentRepository.findById(tournament.getId()).orElseThrow().getStatus());
			assertNull(cache.get("id:" + tournament.getId()));
			assertEquals(TournamentStatus.LIVE,
					tournamentService.getTournamentById(tournament.getId()).status());
		} finally {
			tournamentRepository.deleteById(tournament.getId());
			cache.clear();
			questionsCache.clear();
		}
	}

}
