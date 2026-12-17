package ru.codeq.recipes;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/** Diagnostic probe added to a restored copy, never to the immutable MVP archive. */
@SpringBootTest
@Transactional
class RecipeQueryProbeTest {
  @Autowired private RecipeService service;
  @Autowired private EntityManager entityManager;
  @Autowired private EntityManagerFactory entityManagerFactory;

  @Test
  void measureCatalogQueryCount() {
    entityManager.clear();
    Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    statistics.setStatisticsEnabled(true);
    statistics.clear();
    try {
      var recipes = service.listRecipes();
      long statements = statistics.getPrepareStatementCount();
      System.out.println("QUERY_PROBE_RECIPE_COUNT=" + recipes.size());
      System.out.println("QUERY_PROBE_STATEMENT_COUNT=" + statements);
      System.out.println("QUERY_PROBE_EXPECTED_BASELINE_STATEMENT_COUNT=11");
      assertThat(recipes).hasSize(10);
      assertThat(statements).isPositive();
    } finally {
      statistics.setStatisticsEnabled(false);
    }
  }
}
