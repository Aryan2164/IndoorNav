package com.indoornav.map;

import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import androidx.annotation.Nullable;

import com.indoornav.model.NavigationEdge;
import com.indoornav.model.NavigationNode;
import com.indoornav.model.Room;

import java.util.ArrayList;
import java.util.List;

public class IndoorMapView extends View {

    // Canvas Paints
    private Paint wallPaint;
    private Paint corridorPaint;
    private Paint roomFillPaint;
    private Paint roomStrokePaint;
    private TextPaint roomTextPaint;
    private Paint routePaint;
    private Paint userDotPaint;
    private Paint userAccuracyPaint;
    private Paint destPinPaint;
    private Paint nodePaint;
    private Paint edgePaint;

    // Map Dimensions (in meters)
    private double mapWidthMeters = 60.0;
    private double mapHeightMeters = 40.0;
    private final float baseScale = 20.0f; // pixels per meter

    // Pan & Zoom Matrix
    private final Matrix transformMatrix = new Matrix();
    private final Matrix inverseMatrix = new Matrix();
    private float currentScale = 1.0f;
    private float fitScale = 1f;
    private float translateX, translateY;
    private PointF startPosition;
    private final Paint startPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Gesture Detectors
    private ScaleGestureDetector scaleDetector;
    private GestureDetector gestureDetector;

    // Data elements
    private List<Room> rooms = new ArrayList<>();
    private List<NavigationNode> nodes = new ArrayList<>();
    private List<NavigationEdge> edges = new ArrayList<>();
    private List<NavigationNode> activeRoute = new ArrayList<>();

    // User position & Destination
    private PointF userPosition = null;
    private PointF destinationPosition = null;
    private boolean userPositionUncertain;
    private float userAccuracyRadiusMeters = 2.5f;

    // Layer Toggles
    private boolean showNavigationGraph = false;

    // Callback for Map Tap
    public interface OnMapClickListener {
        void onMapClick(float meterX, float meterY);
        void onRoomSelected(Room room);
    }
    private OnMapClickListener mapClickListener;

    public IndoorMapView(Context context) {
        super(context);
        init(context);
    }

    public IndoorMapView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public IndoorMapView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        wallPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        wallPaint.setColor(Color.parseColor("#334155"));
        wallPaint.setStyle(Paint.Style.STROKE);
        wallPaint.setStrokeWidth(6.0f);

        corridorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        corridorPaint.setColor(Color.WHITE);
        corridorPaint.setStyle(Paint.Style.FILL);

        roomFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        roomFillPaint.setColor(Color.parseColor("#EEF2F6"));
        roomFillPaint.setStyle(Paint.Style.FILL);

        roomStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        roomStrokePaint.setColor(Color.parseColor("#94A3B8"));
        roomStrokePaint.setStyle(Paint.Style.STROKE);
        roomStrokePaint.setStrokeWidth(3.0f);

        roomTextPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        startPaint.setColor(Color.rgb(5, 125, 95));
        roomTextPaint.setColor(Color.parseColor("#0F172A"));
        roomTextPaint.setTextSize(26.0f);
        roomTextPaint.setTextAlign(Paint.Align.CENTER);
        roomTextPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        routePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        routePaint.setColor(Color.parseColor("#2563EB")); // Material Blue
        routePaint.setStyle(Paint.Style.STROKE);
        routePaint.setStrokeWidth(10.0f);
        routePaint.setStrokeCap(Paint.Cap.ROUND);
        routePaint.setStrokeJoin(Paint.Join.ROUND);

        userDotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        userDotPaint.setColor(Color.parseColor("#2563EB"));
        userDotPaint.setStyle(Paint.Style.FILL);

        userAccuracyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        userAccuracyPaint.setColor(Color.parseColor("#443B82F6")); // Translucent
        userAccuracyPaint.setStyle(Paint.Style.FILL);

        destPinPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        destPinPaint.setColor(Color.parseColor("#DC2626")); // Crimson Red
        destPinPaint.setStyle(Paint.Style.FILL);

        nodePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        nodePaint.setColor(Color.parseColor("#64748B"));
        nodePaint.setStyle(Paint.Style.FILL);

        edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        edgePaint.setColor(Color.parseColor("#CBD5E1"));
        edgePaint.setStyle(Paint.Style.STROKE);
        edgePaint.setStrokeWidth(4.0f);

        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                float next = Math.max(fitScale, Math.min(5f * fitScale, currentScale * detector.getScaleFactor()));
                float ratio = next / currentScale;
                translateX = detector.getFocusX() + (translateX - detector.getFocusX()) * ratio;
                translateY = detector.getFocusY() + (translateY - detector.getFocusY()) * ratio;
                currentScale = next;
                invalidate();
                return true;
            }
        });

        gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent event) { return true; }

            @Override public boolean onDoubleTap(MotionEvent event) {
                resetToFit();
                return true;
            }

            @Override
            public boolean onScroll(MotionEvent e1, MotionEvent e2, float distanceX, float distanceY) {
                if (scaleDetector.isInProgress()) return true;
                translateX -= distanceX;
                translateY -= distanceY;
                invalidate();
                return true;
            }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                if (mapClickListener != null) {
                    float[] pts = new float[]{e.getX(), e.getY()};
                    updateTransform();
                    if (!transformMatrix.invert(inverseMatrix)) return false;
                    inverseMatrix.mapPoints(pts);

                    float meterX = pts[0] / baseScale;
                    float meterY = pts[1] / baseScale;

                    // Check if clicked inside a room
                    Room clickedRoom = null;
                    for (Room r : rooms) {
                        float rx = (float) (r.getCenterX() - r.getWidthMeters() / 2.0);
                        float ry = (float) (r.getCenterY() - r.getHeightMeters() / 2.0);
                        float rw = (float) r.getWidthMeters();
                        float rh = (float) r.getHeightMeters();
                        if (meterX >= rx && meterX <= rx + rw && meterY >= ry && meterY <= ry + rh) {
                            clickedRoom = r;
                            break;
                        }
                    }

                    if (clickedRoom != null) {
                        mapClickListener.onRoomSelected(clickedRoom);
                    } else {
                        mapClickListener.onMapClick(meterX, meterY);
                    }
                }
                return true;
            }
        });
    }

    public void setRooms(List<Room> rooms) {
        this.rooms = rooms != null ? rooms : new ArrayList<>();
        invalidate();
    }

    public void setNavigationGraph(List<NavigationNode> nodes, List<NavigationEdge> edges) {
        this.nodes = nodes != null ? nodes : new ArrayList<>();
        this.edges = edges != null ? edges : new ArrayList<>();
        invalidate();
    }

    public void setActiveRoute(List<NavigationNode> route) {
        this.activeRoute = route != null ? route : new ArrayList<>();
        invalidate();
    }

    public void clearRoute() {
        this.activeRoute = new ArrayList<>();
        this.destinationPosition = null;
        this.startPosition = null;
        invalidate();
    }

    public void clearUserPosition() {
        this.userPosition = null;
        invalidate();
    }

    public void setUserPosition(double meterX, double meterY, float accuracyMeters) {
        setUserPosition(meterX, meterY, accuracyMeters, false);
    }

    public void setUserPosition(double meterX, double meterY, float accuracyMeters, boolean uncertain) {
        this.userPositionUncertain = uncertain;
        this.userPosition = new PointF((float) meterX, (float) meterY);
        this.userAccuracyRadiusMeters = accuracyMeters;
        invalidate();
    }

    public void setDestinationPosition(double meterX, double meterY) {
        this.destinationPosition = new PointF((float) meterX, (float) meterY);
        invalidate();
    }

    public void setStartPosition(double x, double y) {
        startPosition = new PointF((float) x, (float) y);
        invalidate();
    }

    public void setMapDimensions(double widthMeters, double heightMeters) {
        if (!Double.isFinite(widthMeters) || !Double.isFinite(heightMeters) || widthMeters <= 0 || heightMeters <= 0
                || (widthMeters == mapWidthMeters && heightMeters == mapHeightMeters)) return;
        mapWidthMeters = widthMeters;
        mapHeightMeters = heightMeters;
        resetToFit();
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        resetToFit();
    }

    public void resetToFit() {
        if (getWidth() == 0 || getHeight() == 0) return;
        float padding = 16 * getResources().getDisplayMetrics().density;
        float width = (float) mapWidthMeters * baseScale;
        float height = (float) mapHeightMeters * baseScale;
        fitScale = Math.min(Math.max(1, getWidth() - 2 * padding) / width,
                Math.max(1, getHeight() - 2 * padding) / height);
        currentScale = fitScale;
        translateX = (getWidth() - width * fitScale) / 2;
        translateY = (getHeight() - height * fitScale) / 2;
        invalidate();
    }

    private void updateTransform() {
        transformMatrix.setScale(currentScale, currentScale);
        transformMatrix.postTranslate(translateX, translateY);
    }

    public void setShowNavigationGraph(boolean show) {
        this.showNavigationGraph = show;
        invalidate();
    }

    public void setOnMapClickListener(OnMapClickListener listener) {
        this.mapClickListener = listener;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        boolean scaleHandled = scaleDetector.onTouchEvent(event);
        boolean gestureHandled = gestureDetector.onTouchEvent(event);
        return scaleHandled || gestureHandled || super.onTouchEvent(event);
    }

    private android.graphics.Bitmap floorImage;
    private boolean drawDemoCorridor = true;

    public void setFloorBackground(android.graphics.Bitmap image, boolean demoCorridor) {
        floorImage = image;
        drawDemoCorridor = demoCorridor;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        canvas.save();
        updateTransform();
        canvas.concat(transformMatrix);

        float mapPixelWidth = (float) (mapWidthMeters * baseScale);
        float mapPixelHeight = (float) (mapHeightMeters * baseScale);

        // 1. Draw outer building boundary
        canvas.drawRect(0, 0, mapPixelWidth, mapPixelHeight, wallPaint);

        // 2. Draw Main Corridor (Y = 18m to 22m)
        float corTop = 18.0f * baseScale;
        float corBottom = 22.0f * baseScale;
        if (drawDemoCorridor && floorImage == null) canvas.drawRect(0, corTop, mapPixelWidth, corBottom, corridorPaint);
        if (floorImage != null) {
            canvas.drawBitmap(floorImage, null, new RectF(0, 0, mapPixelWidth, mapPixelHeight), null);
        }

        // 3. Draw Rooms
        for (Room r : rooms) {
            float rx = (float) ((r.getCenterX() - r.getWidthMeters() / 2.0) * baseScale);
            float ry = (float) ((r.getCenterY() - r.getHeightMeters() / 2.0) * baseScale);
            float rw = (float) (r.getWidthMeters() * baseScale);
            float rh = (float) (r.getHeightMeters() * baseScale);

            // Room Background & Stroke
            canvas.drawRect(rx, ry, rx + rw, ry + rh, roomFillPaint);
            canvas.drawRect(rx, ry, rx + rw, ry + rh, roomStrokePaint);

            // Doorway gap
            float dx = (float) (r.getDoorX() * baseScale);
            float dy = (float) (r.getDoorY() * baseScale);
            canvas.drawCircle(dx, dy, 6.0f, corridorPaint);

        }

        List<RectF> labels = new ArrayList<>();
        float density = getResources().getDisplayMetrics().scaledDensity;
        for (Room room : rooms) {
            String label = room.getRoomNumber();
            if (label == null || label.trim().isEmpty()) label = room.getRoomName();
            if (label == null || label.trim().isEmpty()) continue;
            float width = (float) room.getWidthMeters() * baseScale;
            float height = (float) room.getHeightMeters() * baseScale;
            float size = Math.min(height * .45f, 14 * density / currentScale);
            if (size * currentScale < 9 * density || width <= 8) continue;
            roomTextPaint.setTextSize(size);
            String text = TextUtils.ellipsize(label, roomTextPaint, width - 8, TextUtils.TruncateAt.END).toString();
            if (text.isEmpty() || text.equals("…")) continue;
            float x = (float) room.getCenterX() * baseScale;
            float y = (float) room.getCenterY() * baseScale;
            float half = roomTextPaint.measureText(text) / 2;
            RectF bounds = new RectF(x - half - 2, y - size * .6f, x + half + 2, y + size * .6f);
            boolean overlaps = false;
            for (RectF previous : labels) {
                if (RectF.intersects(previous, bounds)) {
                    overlaps = true;
                    break;
                }
            }
            if (overlaps) continue;
            labels.add(bounds);
            canvas.drawText(text, x, y - (roomTextPaint.ascent() + roomTextPaint.descent()) / 2, roomTextPaint);
        }

        // 4. Draw Walkable Graph (if toggled)
        if (showNavigationGraph) {
            for (NavigationEdge edge : edges) {
                NavigationNode n1 = findNodeById(edge.getSourceNodeId());
                NavigationNode n2 = findNodeById(edge.getTargetNodeId());
                if (n1 != null && n2 != null) {
                    canvas.drawLine(
                            (float) (n1.getX() * baseScale), (float) (n1.getY() * baseScale),
                            (float) (n2.getX() * baseScale), (float) (n2.getY() * baseScale),
                            edgePaint
                    );
                }
            }
            for (NavigationNode n : nodes) {
                canvas.drawCircle((float) (n.getX() * baseScale), (float) (n.getY() * baseScale), 8.0f, nodePaint);
            }
        }

        // 5. Draw Active A* Navigation Route
        if (activeRoute != null && activeRoute.size() > 1) {
            Path routePath = new Path();
            for (int i = 0; i < activeRoute.size(); i++) {
                NavigationNode node = activeRoute.get(i);
                float nx = (float) (node.getX() * baseScale);
                float ny = (float) (node.getY() * baseScale);
                if (i == 0) {
                    routePath.moveTo(nx, ny);
                } else {
                    routePath.lineTo(nx, ny);
                }
            }
            canvas.drawPath(routePath, routePaint);

            // Draw route waypoints
            for (NavigationNode n : activeRoute) {
                canvas.drawCircle((float) (n.getX() * baseScale), (float) (n.getY() * baseScale), 6.0f, routePaint);
            }
        }

        if (startPosition != null) {
            float radius = 9 * getResources().getDisplayMetrics().density / currentScale;
            canvas.drawCircle(startPosition.x * baseScale, startPosition.y * baseScale, radius, startPaint);
        }

        // 6. Draw Selected Destination Pin (Red Marker)
        if (destinationPosition != null) {
            float destPx = destinationPosition.x * baseScale;
            float destPy = destinationPosition.y * baseScale;
            canvas.drawCircle(destPx, destPy, 14.0f, destPinPaint);
            destPinPaint.setColor(Color.WHITE);
            canvas.drawCircle(destPx, destPy, 6.0f, destPinPaint);
            destPinPaint.setColor(Color.parseColor("#DC2626"));
        }

        // 7. Draw User Estimated Position (Blue Marker with Accuracy Ring)
        if (userPosition != null) {
            float userPx = userPosition.x * baseScale;
            float userPy = userPosition.y * baseScale;
            float accuracyPx = userAccuracyRadiusMeters * baseScale;

            // Translucent accuracy circle
            userAccuracyPaint.setColor(userPositionUncertain ? 0x55B45309 : 0x443B82F6);
            canvas.drawCircle(userPx, userPy, accuracyPx, userAccuracyPaint);

            // Blue user dot with white border
            userDotPaint.setColor(Color.WHITE);
            canvas.drawCircle(userPx, userPy, 16.0f, userDotPaint);
            userDotPaint.setColor(userPositionUncertain ? 0xFFB45309 : 0xFF2563EB);
            canvas.drawCircle(userPx, userPy, 12.0f, userDotPaint);
        }

        canvas.restore();
    }

    private NavigationNode findNodeById(Long id) {
        for (NavigationNode n : nodes) {
            if (n.getId().equals(id)) return n;
        }
        return null;
    }
}
