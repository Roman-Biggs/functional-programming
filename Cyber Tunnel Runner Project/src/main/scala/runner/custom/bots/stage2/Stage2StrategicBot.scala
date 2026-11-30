package runner.custom.bots.stage2

import runner.*
import runner.bots.CyberBot
import runner.custom.bots.shared.BotPhysics

class Stage2StrategicBot(seed: Long = 303L) extends CyberBot:
  override def name: String = "Stage2StrategicBot"

  // Пороги бюджета времени (в наносекундах) для защиты от таймаутов в benchmark
  private val CriticalBudgetNs = 120_000L // 120 мкс -> мгновенный short-circuit поиск O(1)
  private val LowBudgetNs      = 400_000L // 400 мкс -> укороченный горизонт (2 шага)
  private val DefaultDepth     = 4        // Комфортный режим -> полный горизонт (4 шага)

  override def decide(observation: Observation): Action =
    observation.upcoming.headOption match
      case None => Action.KeepRunning
      case Some(nextSlice) =>
        val currentLane = observation.hero.lane
        val budget      = observation.timeBudgetNanos

        if budget < CriticalBudgetNs then
          // Экстремальное ускорение: .find() останавливается на первом безопасном действии
          // без создания промежуточных списков и рекурсии
          fastSafeAction(currentLane, nextSlice)
        else
          val maxDepth =
            if budget < LowBudgetNs then 2
            else Math.min(DefaultDepth, observation.upcoming.length)

          val slices = observation.upcoming.take(maxDepth)

          val candidates = BotPhysics
            .validActions(currentLane)
            .filter(act => BotPhysics.isActionSafe(nextSlice, currentLane, act))

          if candidates.isEmpty then Action.KeepRunning
          else
            candidates.maxBy { firstAction =>
              val (lane1, stance1) = BotPhysics.nextState(currentLane, firstAction) // Определение положения тела и полосы бота
              val firstCoins = BotPhysics.coinsCollected(nextSlice, lane1, stance1)
              val (survivedSteps, futureCoins, endsInCenter) = evaluateTrajectory(lane1, slices.tail)

              (
                survivedSteps,                 // 1-й приоритет: глубина выживания
                firstCoins + futureCoins,      // 2-й приоритет: суммарные монеты
                if endsInCenter then 1 else 0, // 3-й приоритет: закончить горизонт в центре
                if lane1 == Lane.Center then 1 else 0 // 4-й приоритет: оказаться в центре сразу на t+1
              )
            }

  // Детерминированный O(1)-поиск с ранней остановкой (эквивалент break в цикле)
  private def fastSafeAction(lane: Lane, slice: TunnelSlice): Action =
    BotPhysics
      .validActions(lane)
      .find(act => BotPhysics.isActionSafe(slice, lane, act))
      .getOrElse(Action.KeepRunning)

  /**
   * Рекурсивная оценка достижимости траектории.
   * Возвращает кортеж: (сколько шагов удалось выжить, максимум собранных монет, финиш в центре).
   */
  private def evaluateTrajectory(
                                  lane: Lane,
                                  remainingSlices: List[TunnelSlice]
                                ): (Int, Int, Boolean) =
    remainingSlices match
      case Nil =>
        (0, 0, lane == Lane.Center)

      case slice :: tail =>
        val safeNextActions = BotPhysics
          .validActions(lane)
          .filter(act => BotPhysics.isActionSafe(slice, lane, act))

        if safeNextActions.isEmpty then
          (0, 0, false)
        else
          safeNextActions
            .map { act =>
              val (nextLane, nextStance) = BotPhysics.nextState(lane, act)
              val coinsHere = BotPhysics.coinsCollected(slice, nextLane, nextStance)
              val (subSteps, subCoins, subCenter) = evaluateTrajectory(nextLane, tail)
              (1 + subSteps, coinsHere + subCoins, subCenter)
            }
            .maxBy(res => (res._1, res._2, if res._3 then 1 else 0))