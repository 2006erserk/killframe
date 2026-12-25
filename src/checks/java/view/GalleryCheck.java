package view;

import audio.Sound;
import config.FeedbackConfig;
import config.Profile;
import javafx.scene.canvas.Canvas;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import static view.Feedback.Beat;
import static view.Rehearsal.Take;

final class GalleryCheck {
    static void run(FeedbackConfig config, Profile profile, Sound sound, GameRenderer renderer) throws Exception {
        Canvas canvas = new Canvas(800,800);
        double sticker = config.death().stop() + config.cuts().stickerHold() * .5;
        double drop = config.death().stop() + config.cuts().stickerHold() + config.cuts().drop() * .57;
        List<Take> missed = new ArrayList<>();
        for (Take take : Take.values()) {
            var run = new Rehearsal(take, config, profile, sound);
            var fx = run.loop.feedback();
            var seen = EnumSet.noneOf(Beat.class);
            var split = EnumSet.noneOf(Beat.class);
            var held = EnumSet.noneOf(Beat.class);
            boolean landed = false, reflect = false, parry = false;
            boolean testedSize = false;
            while (!run.finished()) {
                run.step();
                Beat beat = fx.active();
                if (beat != Beat.NONE) {
                    assert fx.frozen() || beat == Beat.DEATH;
                    if (seen.add(beat)) shot(run, renderer, canvas, beat + "-first");
                    if (!testedSize && (beat == Beat.LAST || beat == Beat.TRIPLE)) {
                        testedSize = true;
                        var at = run.game.getCurrentSession().getCurrentRoom().getPlayer().getCenter();
                        for (int[] size : new int[][]{{480,480}, {1280,720}, {720,1280}}) {
                            canvas.setWidth(size[0]);
                            canvas.setHeight(size[1]);
                            shot(run,renderer,canvas,"size-" + size[0]);
                            if (beat == Beat.LAST) {
                                var transform = ViewTransform.from(canvas,run.game.getCurrentSession().getCurrentRoom());
                                var right = renderer.aim(canvas, run.game, transform.worldToScreenX(at.getX()) + 70,
                                        transform.worldToScreenY(at.getY()));
                                assert right.getX() > .999;
                            }
                        }
                        canvas.setWidth(800);
                        canvas.setHeight(800);
                    }
                    if (fx.phase() >= config.cuts().split() && split.add(beat)) shot(run,renderer,canvas,beat+"-hit");
                    if (fx.phase() >= .70 && held.add(beat)) shot(run,renderer,canvas,beat.toString());
                }
                if (fx.dashLanding != null && !landed) {
                    landed = true;
                    shot(run,renderer,canvas,"land");
                }
                if (!parry && !fx.returns.isEmpty() && beat == Beat.NONE) {
                    parry = true;
                    shot(run,renderer,canvas,"parry");
                }
                if (!reflect && "REFLECT KILL".equals(fx.banner)) {
                    reflect = true;
                    shot(run,renderer,canvas,"reflected");
                }
                if (take == Take.SLOW) {
                    switch (run.tick) {
                        case 66 -> shot(run,renderer,canvas,"before");
                        case 74 -> shot(run,renderer,canvas,"wave");
                        case 78 -> shot(run,renderer,canvas,"bend");
                        case 110 -> shot(run,renderer,canvas,"plan");
                        case 209 -> shot(run,renderer,canvas,"collapse");
                        case 216 -> shot(run,renderer,canvas,"after");
                        case 298 -> shot(run,renderer,canvas,"tap");
                        default -> { }
                    }
                }
                if (run.tick == 64 && (take == Take.DASH || take == Take.KILL)) shot(run,renderer,canvas,"moving");
                if (take == Take.BOSS && (run.tick == 20 || run.tick == 60 || run.tick == 96))
                    shot(run,renderer,canvas,"pose" + run.tick);
                if (fx.death != null && Math.abs(fx.deathAge - sticker) < 1./240)
                    shot(run,renderer,canvas,"sticker");
                if (fx.death != null && Math.abs(fx.deathAge - drop) < 1./240)
                    shot(run,renderer,canvas,"drop");
            }
            boolean ok = switch (take) {
                case DOUBLE, TRIPLE, MULTI, PERFECT, SENDER, LAST -> seen.equals(EnumSet.of(Beat.valueOf(take.name())));
                case OVERKILL -> seen.equals(EnumSet.of(Beat.OVERKILL)) && fx.returns.size() == 3
                        && fx.returns.get(2).ordinal() == 3;
                case BULLET, MELEE, SPIKES -> seen.contains(Beat.DEATH) && fx.death.cause().name().equals(take.name());
                case DASH -> landed && seen.isEmpty();
                case SLOW -> seen.isEmpty() && fx.death == null && fx.slowWave.coverage() == 0;
                case KILL -> !fx.contacts.isEmpty() && seen.isEmpty();
                case REFLECT -> reflect;
                case PARRY -> parry && !seen.contains(Beat.LAST);
                default -> true;
            };
            if (!ok) missed.add(take);
            System.out.printf("%s %s, score %d, wave %d%n",take,seen,
                    run.game.getCurrentSession().score(),run.game.getCurrentSession().getCurrentWave());
        }
        assert missed.isEmpty() : "Missing scenes: " + missed;
        reducedEffects(config,profile,sound,renderer,canvas);
    }

    private static void reducedEffects(FeedbackConfig config, Profile profile, Sound sound,
                                       GameRenderer renderer, Canvas canvas) throws Exception {
        profile.toggleCloseUps();
        try {
            for (Take take : new Take[]{Take.LAST, Take.SENDER, Take.BULLET, Take.PERFECT}) {
                var run = new Rehearsal(take,config,profile,sound);
                while (!run.finished()) {
                    run.step();
                    var fx = run.loop.feedback();
                    assert fx.active() == Beat.NONE || fx.active() == Beat.PERFECT;
                    if (fx.monochrome()) assert Camera.forFrame(run.game.getCurrentSession().getCurrentRoom(),fx).equals(Camera.STILL);
                }
            }
        } finally {
            profile.toggleCloseUps();
        }
        profile.toggleFlashes();
        try {
            for (Take take : new Take[]{Take.LAST, Take.TRIPLE, Take.OVERKILL, Take.SENDER, Take.PERFECT}) {
                var run = new Rehearsal(take,config,profile,sound);
                boolean sampled = false;
                while (!run.finished()) {
                    run.step();
                    var fx = run.loop.feedback();
                    assert fx.active() == Beat.NONE;
                    if (!sampled && fx.bannerTime > 0 && !fx.banner.equals("PARRY")) {
                        shot(run,renderer,canvas,"reduced");
                        sampled = true;
                    }
                }
                assert sampled : take;
            }
        } finally {
            profile.toggleFlashes();
        }
    }

    private static void shot(Rehearsal run, GameRenderer renderer, Canvas canvas, String name) throws Exception {
        run.render(renderer,canvas);
        var image = VisualCheck.Scenes.save(canvas,"gallery/"+run.take+"-"+name);
        var pixels = image.getPixelReader();
        if ((run.take == Take.REFLECT && name.equals("reflected"))
                || (run.take == Take.SENDER && name.equals("reduced"))) {
            // After impact the empty corridor between hero and target should show only the floor.
            for (int y = 390; y < 403; y++) {
                for (int x = 410; x < 475; x++) {
                    assert pixels.getArgb(x,y) == 0xff669999 : "Projectile streak in " + run.take;
                }
            }
        }
        // The two close-ups must retain the black Paint features on a solid coloured face.
        Beat beat = run.loop.feedback().active();
        if (run.take == Take.NORMAL || (beat != Beat.SENDER && beat != Beat.DEATH)) return;
        if (run.take == Take.SPIKES) {
            int black = 0;
            for (int y = 400; y < 480; y++) {
                for (int x = 64; x < 144; x++) {
                    if (pixels.getArgb(x,y) == 0xff000000) black++;
                }
            }
            assert black > 4800 && black < 6300 : "Expected visible spikes on black in " + name;
        }
        int top = beat == Beat.SENDER ? 336 : 405;
        int ink = 0;
        for (int y = top; y < top + 150; y++) {
            for (int x = 375; x < 635; x++) {
                int pixel = pixels.getArgb(x,y);
                assert pixel != 0xffffffff : "White over the face in " + run.take + " " + name;
                if (pixel == 0xff000000) ink++;
            }
        }
        assert ink > 400 : "Missing face in " + run.take + " " + name;
    }
}
