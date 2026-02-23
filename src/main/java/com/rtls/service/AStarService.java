package com.rtls.service;

import com.rtls.config.AppProps;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class AStarService {

	private final AppProps props;

	public AStarService(AppProps props) {
		this.props = props;
	}

	public static class AStarResult {
		public List<double[]> polyline = new ArrayList<>(); // [x,y] factory units
		public double distM;
	}

	private static class Node {
		int cx, cy;
		Node(int cx, int cy){ this.cx=cx; this.cy=cy; }
		@Override public boolean equals(Object o){
			if(this==o) return true;
			if(!(o instanceof Node n)) return false;
			return cx==n.cx && cy==n.cy;
		}
		@Override public int hashCode(){ return Objects.hash(cx,cy); }
	}

	private double scaleXM() { return props.getRealWidthM() / (double) props.getFactoryWidth(); }
	private double scaleYM() { return props.getRealHeightM() / (double) props.getFactoryHeight(); }

	private double distUnitsToM(double dxUnits, double dyUnits) {
		double dx = dxUnits * scaleXM();
		double dy = dyUnits * scaleYM();
		return Math.hypot(dx, dy);
	}

	private int[] toCell(double x, double y) {
		int cx = (int) (Math.max(0, Math.min(props.getFactoryWidth(), x)) / props.getGridCell());
		int cy = (int) (Math.max(0, Math.min(props.getFactoryHeight(), y)) / props.getGridCell());
		return new int[]{cx, cy};
	}

	private double[] toXY(int cx, int cy) {
		return new double[]{
				cx * props.getGridCell() + props.getGridCell() / 2.0,
				cy * props.getGridCell() + props.getGridCell() / 2.0
		};
	}

	public AStarResult astar(boolean[][] blocked, double[] startXY, double[] goalXY) {
		int h = blocked.length;
		int w = blocked[0].length;

		int[] startC = nearestFree(blocked, toCell(startXY[0], startXY[1]), w, h);
		int[] goalC  = nearestFree(blocked, toCell(goalXY[0], goalXY[1]), w, h);

		if (!inBounds(startC, w, h) || !inBounds(goalC, w, h)) return fail();
		if (blocked[startC[1]][startC[0]] || blocked[goalC[1]][goalC[0]]) return fail();

		int[][] nbrs = props.isAllowDiagonal()
				? new int[][]{{1,0},{0,1},{-1,0},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}}
				: new int[][]{{1,0},{0,1},{-1,0},{0,-1}};

		Node start = new Node(startC[0], startC[1]);
		Node goal  = new Node(goalC[0], goalC[1]);

		Map<Node, Node> came = new HashMap<>();
		Map<Node, Double> g = new HashMap<>();

		Comparator<Node> cmp = Comparator.comparingDouble(n ->
				g.getOrDefault(n, Double.POSITIVE_INFINITY) + heuristic(n, goal));
		PriorityQueue<Node> pq = new PriorityQueue<>(cmp);

		g.put(start, 0.0);
		came.put(start, null);
		pq.add(start);

		while (!pq.isEmpty()) {
			Node cur = pq.poll();
			if (cur.cx == goal.cx && cur.cy == goal.cy) break;

			for (int[] dxy : nbrs) {
				int nx = cur.cx + dxy[0];
				int ny = cur.cy + dxy[1];
				if (nx < 0 || nx >= w || ny < 0 || ny >= h) continue;
				if (blocked[ny][nx]) continue;

				double stepUnitsX = dxy[0] * props.getGridCell();
				double stepUnitsY = dxy[1] * props.getGridCell();
				double stepM = distUnitsToM(stepUnitsX, stepUnitsY);

				Node nxt = new Node(nx, ny);
				double ng = g.get(cur) + stepM;

				if (!g.containsKey(nxt) || ng < g.get(nxt)) {
					g.put(nxt, ng);
					came.put(nxt, cur);
					pq.add(nxt);
				}
			}
		}

		if (!came.containsKey(goal)) return fail();

		List<Node> cells = new ArrayList<>();
		Node cur = goal;
		while (cur != null) {
			cells.add(cur);
			cur = came.get(cur);
		}
		Collections.reverse(cells);

		AStarResult r = new AStarResult();
		for (Node n : cells) r.polyline.add(toXY(n.cx, n.cy));

		double total = 0.0;
		for (int i = 0; i < r.polyline.size() - 1; i++) {
			double[] a = r.polyline.get(i);
			double[] b = r.polyline.get(i + 1);
			total += distUnitsToM(b[0] - a[0], b[1] - a[1]);
		}
		r.distM = total;
		return r;
	}

	private boolean inBounds(int[] c, int w, int h) {
		return 0 <= c[0] && c[0] < w && 0 <= c[1] && c[1] < h;
	}

	private int[] nearestFree(boolean[][] blocked, int[] c, int w, int h) {
		if (inBounds(c, w, h) && !blocked[c[1]][c[0]]) return c;
		int cx = c[0], cy = c[1];
		for (int rad = 1; rad <= 25; rad++) {
			for (int dy = -rad; dy <= rad; dy++) {
				for (int dx = -rad; dx <= rad; dx++) {
					int nx = cx + dx;
					int ny = cy + dy;
					if (0 <= nx && nx < w && 0 <= ny && ny < h && !blocked[ny][nx]) return new int[]{nx, ny};
				}
			}
		}
		return c;
	}

	private double heuristic(Node a, Node b) {
		double dcx = (a.cx - b.cx) * props.getGridCell();
		double dcy = (a.cy - b.cy) * props.getGridCell();
		return distUnitsToM(dcx, dcy);
	}

	private AStarResult fail() {
		AStarResult r = new AStarResult();
		r.distM = Double.POSITIVE_INFINITY;
		return r;
	}
}
