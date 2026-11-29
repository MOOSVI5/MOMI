-- ============================================================================
-- Momi Arcade: Online 1v1 Game Rooms, Free + Bought-Credit Stakes,
-- 5% (min 2 cr) Automatic Admin Fee Transfer & Realtime Sync
-- Run this in Supabase Dashboard -> SQL Editor -> New Query -> Run
-- ============================================================================

CREATE TABLE IF NOT EXISTS public.game_rooms (
  id text PRIMARY KEY DEFAULT gen_random_uuid()::text,
  code text NOT NULL UNIQUE CHECK (code ~ '^[0-9]{6}$'),
  game text NOT NULL CHECK (game IN ('LUDO', 'POOL')),
  player1_uid text NOT NULL DEFAULT '',
  player1_name text NOT NULL DEFAULT 'Player 1',
  player2_uid text NOT NULL DEFAULT '',
  player2_name text NOT NULL DEFAULT '',
  status text NOT NULL DEFAULT 'WAITING' CHECK (status IN ('WAITING', 'PLAYING', 'FINISHED')),
  state jsonb NOT NULL DEFAULT '{}'::jsonb,
  turn integer NOT NULL DEFAULT 1 CHECK (turn IN (1, 2)),
  winner text NOT NULL DEFAULT '',
  winner_uid text NOT NULL DEFAULT '',
  stake_credits bigint NOT NULL DEFAULT 0 CHECK (stake_credits >= 0),
  admin_fee_credits bigint NOT NULL DEFAULT 0 CHECK (admin_fee_credits >= 0),
  winner_payout_credits bigint NOT NULL DEFAULT 0 CHECK (winner_payout_credits >= 0),
  settled boolean NOT NULL DEFAULT false,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

-- Upgrade existing game_rooms deployments idempotently
ALTER TABLE public.game_rooms ADD COLUMN IF NOT EXISTS player1_uid text NOT NULL DEFAULT '';
ALTER TABLE public.game_rooms ADD COLUMN IF NOT EXISTS player2_uid text NOT NULL DEFAULT '';
ALTER TABLE public.game_rooms ADD COLUMN IF NOT EXISTS winner_uid text NOT NULL DEFAULT '';
ALTER TABLE public.game_rooms ADD COLUMN IF NOT EXISTS stake_credits bigint NOT NULL DEFAULT 0;
ALTER TABLE public.game_rooms ADD COLUMN IF NOT EXISTS admin_fee_credits bigint NOT NULL DEFAULT 0;
ALTER TABLE public.game_rooms ADD COLUMN IF NOT EXISTS winner_payout_credits bigint NOT NULL DEFAULT 0;
ALTER TABLE public.game_rooms ADD COLUMN IF NOT EXISTS settled boolean NOT NULL DEFAULT false;

CREATE INDEX IF NOT EXISTS idx_game_rooms_code ON public.game_rooms(code);
CREATE INDEX IF NOT EXISTS idx_game_rooms_updated ON public.game_rooms(updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_game_rooms_finished ON public.game_rooms(status, updated_at DESC);

-- Allow Arcade stake, win, fee & refund entries + PKR & Admin Control amounts in credit_transactions
ALTER TABLE public.credit_transactions ADD COLUMN IF NOT EXISTS price_pkr bigint NOT NULL DEFAULT 0;
ALTER TABLE public.credit_transactions DROP CONSTRAINT IF EXISTS credit_transactions_type_check;
ALTER TABLE public.credit_transactions ADD CONSTRAINT credit_transactions_type_check
  CHECK (type IN ('TOP_UP', 'GIFT', 'PERK_UNLOCK', 'POST_BOOST', 'OWNER_GRANT', 'ARCADE_STAKE', 'ARCADE_WIN', 'ARCADE_FEE', 'ARCADE_REFUND'));
ALTER TABLE public.credit_transactions DROP CONSTRAINT IF EXISTS credit_transactions_credits_amount_check;
ALTER TABLE public.credit_transactions ADD CONSTRAINT credit_transactions_credits_amount_check
  CHECK (credits_amount >= 0);
ALTER TABLE public.credit_transactions DROP CONSTRAINT IF EXISTS credit_transactions_payment_method_check;
ALTER TABLE public.credit_transactions ADD CONSTRAINT credit_transactions_payment_method_check
  CHECK (payment_method IN ('GOOGLE_PLAY', 'DEBUG_SANDBOX', 'WALLET_CREDITS', 'OWNER_ADMIN', 'PKR_TRANSFER'));
ALTER TABLE public.credit_transactions DROP CONSTRAINT IF EXISTS credit_transactions_status_check;
ALTER TABLE public.credit_transactions ADD CONSTRAINT credit_transactions_status_check
  CHECK (status IN ('COMPLETED', 'PENDING', 'REJECTED'));

CREATE OR REPLACE FUNCTION public.touch_updated_at()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
  NEW.updated_at = now();
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_touch_game_rooms ON public.game_rooms;
CREATE TRIGGER trg_touch_game_rooms
  BEFORE UPDATE ON public.game_rooms
  FOR EACH ROW
  EXECUTE FUNCTION public.touch_updated_at();

ALTER TABLE public.game_rooms ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS game_rooms_select_all ON public.game_rooms;
CREATE POLICY game_rooms_select_all ON public.game_rooms
  FOR SELECT TO anon, authenticated USING (true);

DROP POLICY IF EXISTS game_rooms_insert_all ON public.game_rooms;
CREATE POLICY game_rooms_insert_all ON public.game_rooms
  FOR INSERT TO anon, authenticated WITH CHECK (true);

DROP POLICY IF EXISTS game_rooms_update_all ON public.game_rooms;
CREATE POLICY game_rooms_update_all ON public.game_rooms
  FOR UPDATE TO anon, authenticated USING (true) WITH CHECK (true);

-- ============================================================================
-- Atomic Arcade Escrow & Settlement RPCs (Enforces Purchased Credits +
-- Automatic 5% / min 2 cr Admin Commission to syali6511@gmail.com)
-- ============================================================================

CREATE OR REPLACE FUNCTION public.arcade_escrow_stake(
  p_room_code text,
  p_player_uid text,
  p_player_name text,
  p_slot integer
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_room public.game_rooms%ROWTYPE;
  v_wallet public.wallets%ROWTYPE;
  v_tx_id text;
  v_is_owner boolean := false;
BEGIN
  SELECT * INTO v_room FROM public.game_rooms WHERE code = p_room_code FOR UPDATE;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'Room % not found', p_room_code;
  END IF;

  IF v_room.stake_credits <= 0 THEN
    RETURN jsonb_build_object('ok', true, 'stake', 0, 'newBalance', null);
  END IF;

  v_tx_id := 'arcade_stake_' || p_room_code || '_p' || p_slot::text;
  IF EXISTS (SELECT 1 FROM public.credit_transactions WHERE tx_id = v_tx_id) THEN
    SELECT * INTO v_wallet FROM public.wallets WHERE user_id = p_player_uid;
    RETURN jsonb_build_object('ok', true, 'stake', v_room.stake_credits, 'newBalance', coalesce(v_wallet.balance, 0));
  END IF;

  SELECT EXISTS (
    SELECT 1 FROM public.profiles
    WHERE user_id = p_player_uid AND lower(email) = 'syali6511@gmail.com'
  ) INTO v_is_owner;

  IF v_is_owner THEN
    INSERT INTO public.wallets(user_id, balance, total_purchased, account_tier)
    VALUES (p_player_uid, greatest(100000, v_room.stake_credits * 10), greatest(100000, v_room.stake_credits * 10), 'VIP')
    ON CONFLICT (user_id) DO UPDATE
    SET balance = greatest(public.wallets.balance, v_room.stake_credits + 100000),
        total_purchased = greatest(public.wallets.total_purchased, 100000),
        updated_at = now();
    SELECT * INTO v_wallet FROM public.wallets WHERE user_id = p_player_uid FOR UPDATE;
  ELSE
    SELECT * INTO v_wallet FROM public.wallets WHERE user_id = p_player_uid FOR UPDATE;
    IF NOT FOUND OR v_wallet.total_purchased <= 0 THEN
      RAISE EXCEPTION 'Credits must be purchased in PKR in Wallet before entering staked matches.';
    END IF;
    IF v_wallet.balance < v_room.stake_credits THEN
      RAISE EXCEPTION 'Insufficient bought credits. Need % credits.', v_room.stake_credits;
    END IF;
  END IF;

  UPDATE public.wallets
  SET balance = balance - v_room.stake_credits,
      total_spent = total_spent + v_room.stake_credits,
      last_tx_id = v_tx_id,
      updated_at = now()
  WHERE user_id = p_player_uid;

  INSERT INTO public.credit_transactions(
    tx_id, type, sender_uid, sender_username, recipient_uid, recipient_username,
    credits_amount, price_usd, payment_method, payment_ref, recipient_claimed, status
  ) VALUES (
    v_tx_id, 'ARCADE_STAKE', p_player_uid, left(coalesce(p_player_name, 'player'), 50),
    'momi_arcade', 'momi_arcade', v_room.stake_credits, 0, 'WALLET_CREDITS', p_room_code, true, 'COMPLETED'
  )
  ON CONFLICT (tx_id) DO NOTHING;

  RETURN jsonb_build_object(
    'ok', true,
    'stake', v_room.stake_credits,
    'newBalance', v_wallet.balance - v_room.stake_credits
  );
END;
$$;

CREATE OR REPLACE FUNCTION public.arcade_refund_waiting_room(
  p_room_code text,
  p_player_uid text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_room public.game_rooms%ROWTYPE;
  v_refund_tx text;
  v_new_balance bigint := 0;
BEGIN
  SELECT * INTO v_room FROM public.game_rooms WHERE code = p_room_code FOR UPDATE;
  IF NOT FOUND THEN
    RETURN jsonb_build_object('ok', true, 'refunded', 0);
  END IF;

  IF v_room.status <> 'WAITING' OR v_room.player2_name <> '' OR v_room.stake_credits <= 0 OR v_room.settled THEN
    RETURN jsonb_build_object('ok', true, 'refunded', 0);
  END IF;

  IF v_room.player1_uid <> p_player_uid THEN
    RETURN jsonb_build_object('ok', false, 'refunded', 0);
  END IF;

  v_refund_tx := 'arcade_refund_' || p_room_code || '_p1';
  IF NOT EXISTS (SELECT 1 FROM public.credit_transactions WHERE tx_id = v_refund_tx) THEN
    UPDATE public.wallets
    SET balance = balance + v_room.stake_credits,
        total_spent = greatest(0, total_spent - v_room.stake_credits),
        last_tx_id = v_refund_tx,
        updated_at = now()
    WHERE user_id = p_player_uid
    RETURNING balance INTO v_new_balance;

    INSERT INTO public.credit_transactions(
      tx_id, type, sender_uid, sender_username, recipient_uid, recipient_username,
      credits_amount, price_usd, payment_method, payment_ref, recipient_claimed, status
    ) VALUES (
      v_refund_tx, 'ARCADE_REFUND', 'momi_arcade', 'momi_arcade',
      p_player_uid, left(coalesce(v_room.player1_name, 'player'), 50),
      v_room.stake_credits, 0, 'WALLET_CREDITS', p_room_code, true, 'COMPLETED'
    )
    ON CONFLICT (tx_id) DO NOTHING;
  END IF;

  UPDATE public.game_rooms
  SET status = 'FINISHED', settled = true, updated_at = now()
  WHERE code = p_room_code;

  RETURN jsonb_build_object('ok', true, 'refunded', v_room.stake_credits, 'newBalance', v_new_balance);
END;
$$;

CREATE OR REPLACE FUNCTION public.arcade_settle_match(
  p_room_code text,
  p_winner_slot integer
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_room public.game_rooms%ROWTYPE;
  v_winner_uid text;
  v_winner_name text;
  v_admin_uid text;
  v_total_pot bigint;
  v_admin_fee bigint;
  v_winner_payout bigint;
  v_win_tx text;
  v_fee_tx text;
BEGIN
  SELECT * INTO v_room FROM public.game_rooms WHERE code = p_room_code FOR UPDATE;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'Room % not found', p_room_code;
  END IF;

  IF v_room.settled THEN
    RETURN jsonb_build_object(
      'alreadySettled', true,
      'winnerPayout', v_room.winner_payout_credits,
      'adminFee', v_room.admin_fee_credits
    );
  END IF;

  v_winner_uid := CASE WHEN p_winner_slot = 1 THEN v_room.player1_uid ELSE v_room.player2_uid END;
  v_winner_name := CASE WHEN p_winner_slot = 1 THEN v_room.player1_name ELSE v_room.player2_name END;

  IF v_room.stake_credits <= 0 THEN
    UPDATE public.game_rooms
    SET status = 'FINISHED',
        winner = coalesce(v_winner_name, ''),
        winner_uid = coalesce(v_winner_uid, ''),
        settled = true,
        updated_at = now()
    WHERE code = p_room_code;

    RETURN jsonb_build_object('settled', true, 'winnerPayout', 0, 'adminFee', 0);
  END IF;

  v_total_pot := v_room.stake_credits * 2;
  v_admin_fee := greatest(2, ceil(v_total_pot * 0.05)::bigint);
  IF v_admin_fee >= v_total_pot THEN
    v_admin_fee := v_total_pot - 1;
  END IF;
  v_winner_payout := v_total_pot - v_admin_fee;

  SELECT user_id INTO v_admin_uid
  FROM public.profiles
  WHERE lower(email) = 'syali6511@gmail.com'
  LIMIT 1;

  v_win_tx := 'arcade_win_' || p_room_code;
  v_fee_tx := 'arcade_fee_' || p_room_code;

  -- Credit winner payout
  IF coalesce(v_winner_uid, '') <> '' AND NOT EXISTS (SELECT 1 FROM public.credit_transactions WHERE tx_id = v_win_tx) THEN
    INSERT INTO public.wallets(user_id, balance, total_earned, last_tx_id)
    VALUES (v_winner_uid, v_winner_payout, v_winner_payout, v_win_tx)
    ON CONFLICT (user_id) DO UPDATE
    SET balance = public.wallets.balance + v_winner_payout,
        total_earned = public.wallets.total_earned + v_winner_payout,
        last_tx_id = v_win_tx,
        updated_at = now();

    INSERT INTO public.credit_transactions(
      tx_id, type, sender_uid, sender_username, recipient_uid, recipient_username,
      credits_amount, price_usd, payment_method, payment_ref, recipient_claimed, status
    ) VALUES (
      v_win_tx, 'ARCADE_WIN', 'momi_arcade', 'momi_arcade',
      v_winner_uid, left(coalesce(v_winner_name, 'winner'), 50),
      v_winner_payout, 0, 'WALLET_CREDITS', p_room_code, true, 'COMPLETED'
    )
    ON CONFLICT (tx_id) DO NOTHING;
  END IF;

  -- Automatically transfer Admin commission (5%, min 2 cr) to syali6511@gmail.com
  IF coalesce(v_admin_uid, '') <> '' AND v_admin_fee > 0 AND NOT EXISTS (SELECT 1 FROM public.credit_transactions WHERE tx_id = v_fee_tx) THEN
    INSERT INTO public.wallets(user_id, balance, total_earned, last_tx_id)
    VALUES (v_admin_uid, v_admin_fee, v_admin_fee, v_fee_tx)
    ON CONFLICT (user_id) DO UPDATE
    SET balance = public.wallets.balance + v_admin_fee,
        total_earned = public.wallets.total_earned + v_admin_fee,
        last_tx_id = v_fee_tx,
        updated_at = now();

    INSERT INTO public.credit_transactions(
      tx_id, type, sender_uid, sender_username, recipient_uid, recipient_username,
      credits_amount, price_usd, payment_method, payment_ref, recipient_claimed, status
    ) VALUES (
      v_fee_tx, 'ARCADE_FEE', 'momi_arcade', 'momi_arcade',
      v_admin_uid, 'momi_admin',
      v_admin_fee, 0, 'WALLET_CREDITS', p_room_code, true, 'COMPLETED'
    )
    ON CONFLICT (tx_id) DO NOTHING;
  END IF;

  UPDATE public.game_rooms
  SET status = 'FINISHED',
      winner = coalesce(v_winner_name, ''),
      winner_uid = coalesce(v_winner_uid, ''),
      admin_fee_credits = v_admin_fee,
      winner_payout_credits = v_winner_payout,
      settled = true,
      updated_at = now()
  WHERE code = p_room_code;

  RETURN jsonb_build_object(
    'settled', true,
    'winnerUid', coalesce(v_winner_uid, ''),
    'winnerPayout', v_winner_payout,
    'adminUid', coalesce(v_admin_uid, ''),
    'adminFee', v_admin_fee
  );
END;
$$;

ALTER TABLE public.game_rooms REPLICA IDENTITY FULL;

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_publication_tables
    WHERE pubname = 'supabase_realtime'
      AND schemaname = 'public'
      AND tablename = 'game_rooms'
  ) THEN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.game_rooms;
  END IF;
END $$;

-- ============================================================================
-- Persistent Ludo Leaderboard (Wins + Games Played across Online & Solo matches)
-- ============================================================================

CREATE TABLE IF NOT EXISTS public.ludo_leaderboard (
  player_key text PRIMARY KEY,
  player_name text NOT NULL DEFAULT 'Player',
  wins integer NOT NULL DEFAULT 0 CHECK (wins >= 0),
  games_played integer NOT NULL DEFAULT 0 CHECK (games_played >= 0),
  credits_won bigint NOT NULL DEFAULT 0 CHECK (credits_won >= 0),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_ludo_leaderboard_rank
  ON public.ludo_leaderboard (wins DESC, games_played DESC, credits_won DESC);

DROP TRIGGER IF EXISTS trg_touch_ludo_leaderboard ON public.ludo_leaderboard;
CREATE TRIGGER trg_touch_ludo_leaderboard
  BEFORE UPDATE ON public.ludo_leaderboard
  FOR EACH ROW
  EXECUTE FUNCTION public.touch_updated_at();

ALTER TABLE public.ludo_leaderboard ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS ludo_leaderboard_select_all ON public.ludo_leaderboard;
CREATE POLICY ludo_leaderboard_select_all ON public.ludo_leaderboard
  FOR SELECT TO anon, authenticated USING (true);

DROP POLICY IF EXISTS ludo_leaderboard_insert_all ON public.ludo_leaderboard;
CREATE POLICY ludo_leaderboard_insert_all ON public.ludo_leaderboard
  FOR INSERT TO anon, authenticated WITH CHECK (true);

DROP POLICY IF EXISTS ludo_leaderboard_update_all ON public.ludo_leaderboard;
CREATE POLICY ludo_leaderboard_update_all ON public.ludo_leaderboard
  FOR UPDATE TO anon, authenticated USING (true) WITH CHECK (true);

CREATE OR REPLACE FUNCTION public.record_ludo_match_result(
  p_winner_key text,
  p_winner_name text,
  p_loser_key text DEFAULT '',
  p_loser_name text DEFAULT '',
  p_credits_won bigint DEFAULT 0
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
  IF coalesce(trim(p_winner_key), '') <> '' THEN
    INSERT INTO public.ludo_leaderboard(player_key, player_name, wins, games_played, credits_won)
    VALUES (
      trim(p_winner_key),
      left(coalesce(nullif(trim(p_winner_name), ''), 'Player'), 40),
      1,
      1,
      greatest(0, coalesce(p_credits_won, 0))
    )
    ON CONFLICT (player_key) DO UPDATE
    SET player_name = left(coalesce(nullif(trim(p_winner_name), ''), public.ludo_leaderboard.player_name), 40),
        wins = public.ludo_leaderboard.wins + 1,
        games_played = public.ludo_leaderboard.games_played + 1,
        credits_won = public.ludo_leaderboard.credits_won + greatest(0, coalesce(p_credits_won, 0)),
        updated_at = now();
  END IF;

  IF coalesce(trim(p_loser_key), '') <> '' AND trim(p_loser_key) <> coalesce(trim(p_winner_key), '') THEN
    INSERT INTO public.ludo_leaderboard(player_key, player_name, wins, games_played, credits_won)
    VALUES (
      trim(p_loser_key),
      left(coalesce(nullif(trim(p_loser_name), ''), 'Opponent'), 40),
      0,
      1,
      0
    )
    ON CONFLICT (player_key) DO UPDATE
    SET player_name = left(coalesce(nullif(trim(p_loser_name), ''), public.ludo_leaderboard.player_name), 40),
        games_played = public.ludo_leaderboard.games_played + 1,
        updated_at = now();
  END IF;

  RETURN jsonb_build_object('ok', true);
END;
$$;

ALTER TABLE public.ludo_leaderboard REPLICA IDENTITY FULL;

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_publication_tables
    WHERE pubname = 'supabase_realtime'
      AND schemaname = 'public'
      AND tablename = 'ludo_leaderboard'
  ) THEN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.ludo_leaderboard;
  END IF;
END $$;

