package runner.custom.bots.shared

import runner.*

object BotPhysics:

  // Все возможные действия бота
  val AllActions: List[Action] = List(
    Action.KeepRunning,
    Action.Duck,
    Action.Jump,
    Action.MoveLeft,
    Action.MoveRight
  )

  // Допустимые действия на определенной полосе
  def validActions(lane: Lane): List[Action] =
    lane match
      case Lane.Left   => List(Action.KeepRunning, Action.Duck, Action.Jump, Action.MoveRight)
      case Lane.Right  => List(Action.KeepRunning, Action.Duck, Action.Jump, Action.MoveLeft)
      case Lane.Center => AllActions

  // Моделирование положения тела и следующей полосы после выбора действия, основываясь на текущем положении
  def nextState(lane: Lane, action: Action): (Lane, Stance) =
    action match
      case Action.MoveLeft    => (lane.left.getOrElse(lane), Stance.Running)
      case Action.MoveRight   => (lane.right.getOrElse(lane), Stance.Running)
      case Action.Jump        => (lane, Stance.Jumping)
      case Action.Duck        => (lane, Stance.Ducking)
      case Action.KeepRunning => (lane, Stance.Running)

  // Проверка выживания на конкретном срезе в заданной полосе и стойке
  def isSafe(slice: TunnelSlice, lane: Lane, stance: Stance): Boolean =
    val crashLow  = slice.hasObstacleAt(lane, Height.Low)  && (stance == Stance.Running || stance == Stance.Ducking)
    val crashMid  = slice.hasObstacleAt(lane, Height.Mid)  && (stance == Stance.Running)
    val crashHigh = slice.hasObstacleAt(lane, Height.High) && (stance == Stance.Jumping)
    !(crashLow || crashMid || crashHigh)

  // Проверка безопасности действия на ближайшем срезе
  def isActionSafe(slice: TunnelSlice, currentLane: Lane, action: Action): Boolean =
    val (nextLane, nextStance) = nextState(currentLane, action)
    isSafe(slice, nextLane, nextStance)

  // Подсчет монет, которые герой соберет на срезе в заданной полосе и стойке
  def coinsCollected(slice: TunnelSlice, lane: Lane, stance: Stance): Int =
    stance match
      case Stance.Running =>
        slice.coinAt(lane, Height.Low).getOrElse(0) +
          slice.coinAt(lane, Height.Mid).getOrElse(0)
      case Stance.Jumping =>
        slice.coinAt(lane, Height.High).getOrElse(0)
      case Stance.Ducking =>
        slice.coinAt(lane, Height.Low).getOrElse(0)