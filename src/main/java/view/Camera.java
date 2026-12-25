package view;

import model.room.Room;
import model.utils.Vector2D;

/** Arena coordinates in tiles. The HUD stays outside this transform. */
record Camera(double scale, double x, double y) {
    static final Camera STILL = new Camera(1, 0, 0);

    static Camera forFrame(Room room, Feedback fx) {
        switch (fx.active()) {
            case DOUBLE, TRIPLE, MULTI, OVERKILL -> { return group(room, fx); }
            default -> { }
        }
        if (!fx.monochrome()) return new Camera(1, fx.shakeX(), fx.shakeY());
        if (fx.killSites.isEmpty() || fx.profile.shake() == 0 || !fx.profile.closeUps()) return STILL;

        // Show contact at the original scale, cut in twice, then hold until colour returns.
        double age = fx.perfectAge();
        if (age < .014) return STILL;
        double scale = 1 + (age < .030 ? .24 : .44) * fx.profile.shake();
        Vector2D hit = fx.killSites.getLast();
        Vector2D hero = room.getPlayer().getCenter();
        double left = hero.getX(), right = left, top = hero.getY(), bottom = top;
        for (Vector2D site : fx.killSites) {
            left = Math.min(left, site.getX());
            right = Math.max(right, site.getX());
            top = Math.min(top, site.getY());
            bottom = Math.max(bottom, site.getY());
        }
        // A late ricochet can finish on the opposite wall. Keep both ends of the attack in view.
        double w = room.getWidth(), h = room.getHeight();
        scale = Math.min(scale, Math.min((w - 2) / (right - left + .7), (h - 2) / (bottom - top + .7)));
        if (scale <= 1) return STILL;
        return new Camera(scale, offset(hit.getX(), scale, left, right, w),
                offset(hit.getY(), scale, top, bottom, h));
    }

    // Fit real coordinates into the aperture in a single cut. Keep the survivor in a double visible.
    private static Camera group(Room room, Feedback fx) {
        if (!fx.profile.closeUps() || fx.profile.shake() == 0) return STILL;
        Vector2D p = room.getPlayer().getCenter();
        double x0 = p.getX(), x1 = x0, y0 = p.getY(), y1 = y0;
        boolean volley = fx.active() == Feedback.Beat.OVERKILL;
        var points = new java.util.ArrayList<Vector2D>();
        if (!volley) {
            for (var c : fx.contacts) points.add(c.hit().at());
            for (var e : room.getEnemies()) points.add(e.getCenter());
        }
        for (var b : room.getBullets()) if (!volley || !b.isEnemyBullet()) points.add(b.getCenter());
        for (Vector2D point : points) {
            x0 = Math.min(x0,point.getX()); x1 = Math.max(x1,point.getX());
            y0 = Math.min(y0,point.getY()); y1 = Math.max(y1,point.getY());
        }
        double w = room.getWidth(), h = room.getHeight();
        double scale = Math.min(1 + fx.profile.shake() * (volley ? 1.8 : .86),
                Math.min((w-2)/(x1-x0+1.6),(h-2)/(y1-y0+1.6)));
        if (scale <= 1) return STILL;
        return new Camera(scale, Math.clamp((w-scale*(x0+x1))/2, (w-1)*(1-scale),1-scale),
                Math.clamp((h-scale*(y0+y1))/2, (h-1)*(1-scale),1-scale));
    }

    private static double offset(double hit, double scale, double low, double high, double size) {
        double pivot = Math.clamp(hit + .55 * (hit - size / 2), 1, size - 1);
        double min = 1 - (low - .35) * scale;
        double max = size - 1 - (high + .35) * scale;
        return Math.clamp((1 - scale) * pivot, min, Math.max(min, max));
    }
}
