package view;

import audio.Cue;
import audio.Sound;
import config.FeedbackConfig;
import config.FeedbackConfig.Impact;
import config.Profile;
import javafx.scene.paint.Color;
import model.game.GameEvent;
import model.game.GameSession;
import model.utils.Vector2D;

import java.util.ArrayList;
import java.util.List;

/** One director per run. Facts are collected before the single winning accent is presented. */
public final class Feedback {
    static final Color MINT = Color.web("#66cc99"), ORANGE = Color.web("#ff9900"), PURPLE = Color.web("#993399");
    enum Drawing { POP, DEFLECT, SMASH }
    // Priority is ascending. The winner replaces the current candidate, never queues it.
    enum Beat {
        NONE, CLEAR, KILL, PARRY, REFLECT, LAST, DOUBLE, SENDER, OVERKILL, TRIPLE, MULTI, PERFECT, DEATH;
        Beat or(Beat other) { return ordinal() >= other.ordinal() ? this : other; }
    }
    record Flash(Vector2D at, Vector2D direction, Drawing drawing, double width, double start) {}
    record Contact(GameEvent.Kill hit, double time) {}

    final FeedbackConfig config;
    final Profile profile;
    private final Sound sound;
    final SlowWave slowWave;
    final Particles pieces;
    final List<Flash> flashes = new ArrayList<>();
    final List<Vector2D> killSites = new ArrayList<>();
    final List<Contact> contacts = new ArrayList<>(4);
    final List<GameEvent.Parry> returns = new ArrayList<>(3);
    final Color yellow, red, violet, mint;
    Vector2D dashOrigin, dashLanding, dashStart, dashEnd, dashDirection;
    private final GameSession session;
    private double stopUntil, trauma, shakeStart, dashStopSpent;
    private Vector2D kick = new Vector2D(1, 0);
    private boolean hitThisDash, justLanded;
    double realTime, bannerTime, trailLife, deathAge;
    boolean newBest;
    String banner = "";
    GameEvent.Death death;
    GameEvent.Parry danger;
    GameEvent.Kill sender;
    int streak;
    private double perfectStart = Double.NEGATIVE_INFINITY;
    private double lastCut = Double.NEGATIVE_INFINITY, lastDuel = lastCut, lastParry = lastCut;
    private double cutUntil, cutStart;
    private Beat cut = Beat.NONE, candidate = Beat.NONE, pending = Beat.NONE, title = Beat.NONE;
    private boolean hasContact;
    private Impact impact;

    public Feedback(GameSession session, FeedbackConfig config, Profile profile, Sound sound) {
        this.session = session;
        this.config = config;
        this.profile = profile;
        this.sound = sound;
        slowWave = new SlowWave(sound);
        pieces = new Particles(config.particles());
        var palette = config.palette();
        yellow = Color.web(palette.yellow());
        red = Color.web(palette.red());
        violet = Color.web(palette.violet());
        mint = Color.web(palette.mint());
    }

    public void resolveStep() {
        session.drainEvents(this::collect);
        resolve();
    }

    // Single event injection for isolated checks.
    void accept(GameEvent event) {
        collect(event);
        resolve();
    }

    private void offer(Beat beat) { candidate = candidate.or(beat); }

    private void collect(GameEvent event) {
        switch (event) {
            case GameEvent.Dash d -> {
                if (title == Beat.NONE && !banner.equals("PERFECT")) bannerTime = 0;
                dashStart = dashOrigin = d.at();
                dashDirection = d.direction();
                dashEnd = dashLanding = null;
                hitThisDash = false;
                dashStopSpent = 0;
                danger = null;
                returns.clear();
                sound.play(Cue.DASH);
            }
            case GameEvent.Land l -> {
                dashEnd = dashLanding = l.at();
                justLanded = true;
                trailLife = session.getGameConfig().getPlayerDashTrailDurationSeconds();
                if (!hitThisDash) sound.play(Cue.LAND);
            }
            case GameEvent.Ready r -> sound.play(Cue.READY);
            case GameEvent.Slow s -> {
                if (!session.isGameOver()) slowWave.change(s.active());
            }
            case GameEvent.Shot s -> sound.play(Cue.SHOT);
            case GameEvent.Parry p -> {
                mark(config.parry(), p.at(), p.direction(), ORANGE, Drawing.DEFLECT);
                if (returns.size() < 3) returns.add(p);
                if (p.ordinal() == 3) offer(Beat.OVERKILL);
                else offer(Beat.PARRY);
                if (danger == null && p.timeToPlayer() <= config.cuts().danger()
                        && realTime - lastDuel >= config.cuts().lastCooldown()) {
                    danger = p;
                    offer(Beat.LAST);
                }
            }
            case GameEvent.Kill k -> {
                killSites.add(k.at());
                streak = k.streak();
                if (streak == 1) contacts.clear();
                if (contacts.size() == 4) contacts.removeFirst();
                contacts.add(new Contact(k, realTime));
                if (k.returned()) sender = k;
                Impact tier = streak == 3 || streak == 4 ? config.tripleKill() : streak == 2 ? config.doubleKill()
                        : k.reflected() ? config.reflect() : config.kill();
                mark(tier, k.at(), k.direction(), k.shooter() ? ORANGE : Color.RED,
                        streak == 3 || streak == 4 ? Drawing.SMASH : Drawing.POP);
                scoreChanged();
                offer(k.returned() ? Beat.SENDER : k.reflected() ? Beat.REFLECT : Beat.KILL);
                if (streak == 2) offer(Beat.DOUBLE);
                if (streak == 3) offer(Beat.TRIPLE);
                if (streak == 4) offer(Beat.MULTI);
            }
            case GameEvent.PerfectHit p -> offer(Beat.PERFECT);
            case GameEvent.Cleared c -> {
                if (c.perfect()) {
                    if (!Double.isFinite(perfectStart)) offer(Beat.PERFECT);
                } else offer(Beat.CLEAR);
                scoreChanged();
            }
            case GameEvent.NextWave w -> {
                // A title can finish on the empty lower wall. No old impact or sound follows it.
                title = pending = cut = Beat.NONE;
                pieces.clear();
                flashes.clear();
                killSites.clear();
                contacts.clear();
                returns.clear();
                sender = null;
                danger = null;
                streak = 0;
                perfectStart = Double.NEGATIVE_INFINITY;
                dashOrigin = dashLanding = dashStart = dashEnd = dashDirection = null;
                trauma = trailLife = stopUntil = 0;
                sound.nextWave();
            }
            case GameEvent.Death d -> {
                cancelSlowMotion();
                death = d;
                bannerTime = 0;
                pieces.clear();
                flashes.clear();
                mark(config.death(), d.at(), d.at().subtract(d.source()).normalize(), mint, Drawing.POP);
                offer(Beat.DEATH);
            }
        }
    }

    private void mark(Impact tier, Vector2D at, Vector2D direction, Color color, Drawing drawing) {
        hasContact = true;
        kick = direction;
        if (impact == null || tier.stop() > impact.stop()) impact = tier;
        pieces.burst(session.getCurrentRoom(), at, direction, color, tier.pieces(), drawing == Drawing.DEFLECT);
        if (profile.flashes()) flashes.add(new Flash(at, direction, drawing, tier.width(), realTime));
    }

    private void resolve() {
        Beat beat = candidate;
        candidate = Beat.NONE;
        boolean moving = session.getCurrentRoom().getPlayer().isDashing();
        // Keep only the best group result until landing. Every victim still gets a mark at contact.
        if (moving && beat.ordinal() >= Beat.DOUBLE.ordinal() && beat.ordinal() < Beat.PERFECT.ordinal()) {
            pending = pending.or(beat);
            beat = Beat.KILL;
        }
        if (!moving || beat == Beat.PERFECT || beat == Beat.DEATH) {
            beat = beat.or(pending);
            pending = Beat.NONE;
        }
        if (beat != Beat.NONE) present(beat);
        if (hasContact) hitThisDash = true;
        hasContact = false;
        impact = null;
    }

    private void present(Beat beat) {
        var cuts = config.cuts();
        boolean sameAttack = contacts.size() == 2
                && contacts.getFirst().hit().dash() == contacts.getLast().hit().dash();
        boolean portrait = beat == Beat.LAST || beat == Beat.SENDER || beat == Beat.DEATH;
        boolean eligible = profile.flashes() && (!portrait || profile.closeUps())
                && (beat != Beat.DOUBLE || sameAttack)
                && (beat.ordinal() >= Beat.LAST.ordinal());
        double duration = switch (beat) {
            case LAST -> cuts.lastChance();
            case SENDER -> cuts.sender();
            case OVERKILL -> cuts.overkill();
            case DOUBLE -> config.doubleKill().stop();
            case TRIPLE -> config.tripleKill().stop();
            case MULTI -> cuts.multi();
            case PERFECT -> config.perfect().stop();
            case DEATH -> config.death().stop();
            default -> 0;
        };
        double local = impact == null ? 0 : impact.stop();
        // A suppressed group cut should only cost a single ordinary contact.
        if (impact == config.doubleKill() || impact == config.tripleKill()) {
            local = contacts.getLast().hit().reflected() ? config.reflect().stop() : config.kill().stop();
        }
        if (beat == Beat.KILL && session.getCurrentRoom().getPlayer().isDashing()) {
            local = hitThisDash ? 0 : config.kill().stop();
        }
        // A second bullet in the same dash gets a spark and a click, not a second pause.
        if (beat == Beat.PARRY && returns.size() > 1 && session.getCurrentRoom().getPlayer().isDashing())
            local = 0;
        boolean replacing = active() != Beat.NONE;
        boolean show = eligible && (replacing ? beat.ordinal() > cut.ordinal() : realTime - lastCut >= cuts.interval());
        if (beat == Beat.DEATH && !show) cut = Beat.NONE;
        if (show) {
            if (!replacing) {
                lastCut = cutStart = realTime;
                hold(duration);
                cutUntil = Math.min(stopUntil, realTime + duration);
            }
            cut = beat;
            if (beat == Beat.LAST) lastDuel = realTime;
        } else if (!replacing) {
            hold(beat == Beat.PERFECT ? duration : local);
        }
        if (impact != null) {
            trauma = Math.max(trauma, impact.trauma());
            shakeStart = realTime;
        }
        double contactDelay = show ? Math.max(0, cutStart + (cutUntil - cutStart) * cuts.split() - realTime) : 0;
        switch (beat) {
            case CLEAR -> sound.play(Cue.CLEAR);
            case KILL -> {
                if (streak > 4) announce(Beat.MULTI, "MULTI KILL");
                if (!hitThisDash || !session.getCurrentRoom().getPlayer().isDashing()) sound.play(Cue.HIT);
            }
            case PARRY, LAST -> {
                if (beat == Beat.LAST && show) {
                    bannerTime = 0;
                    sound.accent(Cue.PARRY, contactDelay);
                } else {
                    if (realTime - lastParry >= cuts.parryRepeat()) announce(Beat.PARRY, "PARRY");
                    sound.play(Cue.PARRY);
                }
                lastParry = realTime;
            }
            case DOUBLE -> { announce(beat, "DOUBLE KILL"); sound.accent(Cue.COMBO, 0); }
            case TRIPLE -> { announce(beat, "TRIPLE KILL"); sound.accent(Cue.TRIPLE, 0); }
            case MULTI -> { announce(beat, "MULTI KILL"); sound.accent(Cue.MULTI, 0); }
            case REFLECT -> { announce(beat, "REFLECT KILL"); sound.accent(Cue.REFLECT, 0); }
            case SENDER -> { announce(beat, "RETURN TO SENDER"); sound.accent(Cue.SENDER, contactDelay); }
            case OVERKILL -> { announce(beat, "OVERKILL"); sound.accent(Cue.VOLLEY, 0); }
            case PERFECT -> {
                perfectStart = realTime;
                announce(beat, "PERFECT");
                double hold = Math.max(0, stopUntil - realTime);
                bannerTime = hold + cuts.perfectCaption();
                sound.accent(Cue.PERFECT, hold * .26);
            }
            case DEATH -> sound.accent(Cue.DEATH, contactDelay);
            default -> { }
        }
    }

    private void hold(double seconds) {
        double extension = Math.max(0, realTime + seconds - Math.max(stopUntil, realTime));
        if ((dashStart != null && (dashEnd == null || justLanded)) && death == null) {
            extension = Math.min(extension, Math.max(0, config.timing().stopBudget() - dashStopSpent));
            dashStopSpent += extension;
        }
        stopUntil = Math.max(stopUntil, realTime) + extension;
    }

    Beat active() {
        if (!profile.flashes() || realTime >= cutUntil - 1e-9) return Beat.NONE;
        if (!profile.closeUps() && (cut == Beat.LAST || cut == Beat.SENDER || cut == Beat.DEATH)) return Beat.NONE;
        return cut;
    }
    double phase() { return (realTime - cutStart) / Math.max(1e-9, cutUntil - cutStart); }
    double perfectAge() { return realTime - perfectStart; }
    boolean monochrome() { return active() == Beat.PERFECT; }

    private void scoreChanged() {
        if (session.score() > profile.best()) {
            newBest = true;
            profile.record(session.score());
        }
    }

    private void announce(Beat beat, String text) {
        if (bannerTime > 0 && beat.ordinal() < title.ordinal()) return;
        title = beat;
        banner = text;
        bannerTime = config.timing().banner();
    }

    public boolean frozen() { return realTime < stopUntil - 1e-9; }
    public void cancelSlowMotion() { slowWave.cancel(); }
    public void advanceSlowWave(double dt) { slowWave.advance(dt); }
    public boolean showingDeath() { return death != null && deathAge < config.timing().deathScene(); }

    public double advanceReal(double dt) {
        double held = Math.clamp(stopUntil - realTime, 0, dt);
        double previousDeath = deathAge;
        realTime += dt;
        if (death != null) {
            deathAge += dt;
            double plop = config.death().stop() + config.cuts().stickerHold() + config.cuts().drop();
            if (previousDeath < plop && deathAge >= plop) sound.play(Cue.PLOP);
        }
        trauma = Math.max(0, trauma - config.camera().decay() * dt);
        bannerTime = bannerTime <= dt + 1e-9 ? 0 : bannerTime - dt;
        flashes.removeIf(f -> realTime - f.start() >= config.timing().flash());
        return dt - held;
    }

    public void advanceScene(double dt) {
        // A single frame can contain both the last step of stamina and the first steps of collapse.
        advanceSlowWave(dt);
        justLanded = false;
        pieces.advance(session.isSlowMotionRunning() ? dt * config.motion().slowEffects() : dt);
        if (dashEnd != null) {
            trailLife = Math.max(0, trailLife - dt);
            if (trailLife == 0) dashStart = dashEnd = dashDirection = null;
        }
    }

    private double shake() {
        if (active() != Beat.NONE) return 0;
        int frame = (int) ((realTime - shakeStart) * config.camera().frequency());
        double pose = frame == 0 ? 1 : frame == 1 ? -.46 : frame == 2 ? .18 : 0;
        return config.camera().offset() * trauma * trauma * profile.shake() * pose;
    }
    public double shakeX() { return kick.getX() * shake(); }
    public double shakeY() { return kick.getY() * shake(); }
}
