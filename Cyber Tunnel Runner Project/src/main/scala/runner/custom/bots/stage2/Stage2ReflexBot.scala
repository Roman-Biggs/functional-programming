package runner.custom.bots.stage2

import runner.*
import runner.bots.CyberBot

class Stage2ReflexBot(seed: Long = 202L) extends CyberBot:

  // Анализирует только ближайший срез. При комбо Low + High на центральной полосе детерминированно выбирает MoveLeft
  // При обычных препятствиях - минимально необходимое действие

  override def name: String = "Stage2ReflexBot"

  override def decide(observation: Observation): Action =
    observation.upcoming.headOption match
      case None => Action.KeepRunning
      case Some(nextSlice) =>
        val lane    = observation.hero.lane
        val hasLow  = nextSlice.hasObstacleAt(lane, Height.Low)
        val hasMid  = nextSlice.hasObstacleAt(lane, Height.Mid)
        val hasHigh = nextSlice.hasObstacleAt(lane, Height.High)

        (hasLow, hasMid, hasHigh) match
          // Комбо Low + High: смена полосы
          case (true, _, true) =>
            lane match
              case Lane.Left   => Action.MoveRight
              case Lane.Right  => Action.MoveLeft
              case Lane.Center => Action.MoveLeft

          // Препятствие внизу: прыжок
          case (true, _, false) =>
            Action.Jump

          // Препятствие на уровне груди: присед
          case (false, true, _) =>
            Action.Duck

          // Иначе - бег прямо
          case _ =>
            Action.KeepRunning