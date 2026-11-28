-- ============================================================================
-- Momi Arcade: Online 1v1 Game Rooms Table + RLS + Realtime Sync
-- Run this in Supabase Dashboard -> SQL Editor -> New Query -> Run
-- ============================================================================

CREATE TABLE IF NOT EXISTS public.game_rooms (
  id text PRIMARY KEY DEFAULT gen_random_uuid()::text,
  code text NOT NULL UNIQUE CHECK (code ~ '^[0-9]{6}$'),
  game text NOT NULL CHECK (game IN ('LUDO', 'POOL')),
  player1_name text NOT NULL DEFAULT 'Player 1',
  player2_name text NOT NULL DEFAULT '',
  status text NOT NULL DEFAULT 'WAITING' CHECK (status IN ('WAITING', 'PLAYING', 'FINISHED')),
  state jsonb NOT NULL DEFAULT '{}'::jsonb,
  turn integer NOT NULL DEFAULT 1 CHECK (turn IN (1, 2)),
  winner text NOT NULL DEFAULT '',
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_game_rooms_code ON public.game_rooms(code);
CREATE INDEX IF NOT EXISTS idx_game_rooms_updated ON public.game_rooms(updated_at DESC);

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
