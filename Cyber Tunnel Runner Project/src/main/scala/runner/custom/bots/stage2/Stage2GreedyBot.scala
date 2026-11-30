package runner.custom.bots.stage2

import runner.*
import runner.bots.CyberBot
import runner.custom.bots.shared.BotPhysics

class Stage2GreedyBot(seed: Long = 101L) extends CyberBot:

  // Выбирает безопасное действие, которое приносит максимум монет на ближайшем срезе
  // (а если на ближайшем срезе монет поровну — подглядывает на 1 шаг дальше,
  // чтобы не упустить монету на соседней полосе),
  // полностью исключая самоубийственные ходы.

  override def name: String = "Stage2GreedyBot"

  override def decide(observation: Observation): Action =
    observation.upcoming match
      case Nil => Action.KeepRunning
      case nextSlice :: tail =>
        val currentLane = observation.hero.lane
        val safeMoves = BotPhysics
          .validActions(currentLane)
          .filter(act => BotPhysics.isActionSafe(nextSlice, currentLane, act))

        if safeMoves.isEmpty then Action.KeepRunning
        else
          // Оцениваем каждое безопасное действие по монетам на t+1 и потенциальным монетам на t+2
          safeMoves.maxBy { act =>
            val (lane1, stance1) = BotPhysics.nextState(currentLane, act)
            val immediateCoins = BotPhysics.coinsCollected(nextSlice, lane1, stance1)

            val nextStepBestCoins = tail.headOption match
              case None => 0
              case Some(slice2) =>
                BotPhysics
                  .validActions(lane1)
                  .filter(act2 => BotPhysics.isActionSafe(slice2, lane1, act2))
                  .map { act2 =>
                    val (lane2, stance2) = BotPhysics.nextState(lane1, act2)
                    BotPhysics.coinsCollected(slice2, lane2, stance2)
                  }
                  .maxOption
                  .getOrElse(-100) // Штраф, если действие ведет в тупик на t+2

            // Приоритет мгновенным монетам, затем перспективе на следующий тик
            (immediateCoins * 10 + nextStepBestCoins, lane1 == Lane.Center)
          }