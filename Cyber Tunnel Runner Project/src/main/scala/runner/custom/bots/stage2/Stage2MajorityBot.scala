package runner.custom.bots.stage2

import runner.*
import runner.bots.CyberBot
import runner.custom.bots.shared.BotPhysics

class Stage2MajorityBot(seed: Long = 0L) extends CyberBot:
  override def name: String = "MajorityEnsembleBot"

  private val reflexBot    = new Stage2ReflexBot(seed + 202L)
  private val greedyBot    = new Stage2GreedyBot(seed + 101L)
  private val strategicBot = new Stage2StrategicBot(seed + 303L)

  // При бюджете < 100 мкс пропускаем консилиум и работаем напрямую через O(1) ReflexBot
  private val FastBypassBudgetNs = 100_000L

  override def decide(observation: Observation): Action =
    observation.upcoming.headOption match
      case None => Action.KeepRunning
      case Some(nextSlice) =>
        if observation.timeBudgetNanos < FastBypassBudgetNs then
          reflexBot.decide(observation)
        else
          val currentLane = observation.hero.lane

          // 1. Получаем независимые предложения от триады MISD
          val reflexVote    = reflexBot.decide(observation)
          val strategicVote = strategicBot.decide(observation)
          val greedyVote    = greedyBot.decide(observation)

          // 2. SAFETY VETO: отсеиваем любые действия, ведущие к аварии на t+1, ДО подсчета голосов
          val safeReflexOpt    = Option.when(BotPhysics.isActionSafe(nextSlice, currentLane, reflexVote))(reflexVote)
          val safeStrategicOpt = Option.when(BotPhysics.isActionSafe(nextSlice, currentLane, strategicVote))(strategicVote)
          val safeGreedyOpt    = Option.when(BotPhysics.isActionSafe(nextSlice, currentLane, greedyVote))(greedyVote)

          val validVotes = List(safeReflexOpt, safeStrategicOpt, safeGreedyOpt).flatten

          if validVotes.isEmpty then Action.KeepRunning
          else
            // Группируем безопасные голоса: Action -> количество голосов
            val voteCounts: Map[Action, Int] = validVotes.groupBy(identity).view.mapValues(_.size).toMap
            val maxVotes = voteCounts.values.max

            if maxVotes >= 2 then
              // Есть большинство (2:1 или 3:0) среди гарантированно безопасных действий
              voteCounts.maxBy(_._2)._1
            else
              // 3. РАЗРЕШЕНИЕ НИЧЬЕЙ (1 : 1 : 1): приоритет у безопасного стратега или рефлекса, но не у жадного бота
              safeStrategicOpt
                .orElse(safeReflexOpt)
                .getOrElse(validVotes.head)