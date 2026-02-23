package com.rtls.service;

import com.rtls.config.AppProps;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;

@Service
public class ImageGridService {

	private final AppProps props;

	private volatile boolean[][] blocked; // [cy][cx]
	private volatile BufferedImage occDebug;

	public ImageGridService(AppProps props) {
		this.props = props;
	}

	public synchronized void buildIfNeeded(boolean force) {
		if (!force && blocked != null && occDebug != null) return;

		String maskPath = props.getObstacleMaskImage();
		if (maskPath == null || maskPath.isBlank()) {
			throw new IllegalStateException("Missing config: app.obstacleMaskImage (null/blank)");
		}

		try {
			BufferedImage mask = ImageIO.read(new File(maskPath));
			if (mask == null) throw new IllegalStateException("mask image read returned null: " + maskPath);

			if (props.getMaskBlurRadius() > 0) {
				mask = gaussianBlur3x3(mask);
			}

			int mw = mask.getWidth();
			int mh = mask.getHeight();

			int gridW = (props.getFactoryWidth() / props.getGridCell()) + 1;
			int gridH = (props.getFactoryHeight() / props.getGridCell()) + 1;

			boolean[][] blk = new boolean[gridH][gridW];

			double[][] offsets = new double[][]{
					{-0.25, -0.25}, {0.25, -0.25}, {-0.25, 0.25}, {0.25, 0.25}, {0.0, 0.0}
			};

			for (int cy = 0; cy < gridH; cy++) {
				for (int cx = 0; cx < gridW; cx++) {
					double xCenter = cx * props.getGridCell() + props.getGridCell() / 2.0;
					double yCenter = cy * props.getGridCell() + props.getGridCell() / 2.0;

					double sum = 0;
					int n = 0;
					for (double[] off : offsets) {
						double sx = xCenter + off[0] * props.getGridCell();
						double sy = yCenter + off[1] * props.getGridCell();

						int[] pxpy = factoryToImagePx(sx, sy, mw, mh);
						int gray = getGray(mask, pxpy[0], pxpy[1]);
						sum += gray;
						n++;
					}
					double v = sum / Math.max(1, n);
					blk[cy][cx] = v <= props.getMaskBlockedIfDarkerThan();
				}
			}

			// dilate
			if (props.getObstacleDilateCells() > 0) {
				int dil = props.getObstacleDilateCells();
				boolean[][] out = new boolean[gridH][gridW];
				for (int y = 0; y < gridH; y++) System.arraycopy(blk[y], 0, out[y], 0, gridW);
				for (int y = 0; y < gridH; y++) {
					for (int x = 0; x < gridW; x++) {
						if (!blk[y][x]) continue;
						for (int dy = -dil; dy <= dil; dy++) {
							for (int dx = -dil; dx <= dil; dx++) {
								int nx = x + dx, ny = y + dy;
								if (0 <= nx && nx < gridW && 0 <= ny && ny < gridH) out[ny][nx] = true;
							}
						}
					}
				}
				blk = out;
			}

			// debug image (white path, black obstacle), flip vertically for view
			BufferedImage dbg = new BufferedImage(gridW, gridH, BufferedImage.TYPE_INT_RGB);
			for (int y = 0; y < gridH; y++) {
				for (int x = 0; x < gridW; x++) {
					boolean b = blk[y][x];
					int yy = (gridH - 1 - y);
					dbg.setRGB(x, yy, b ? Color.BLACK.getRGB() : Color.WHITE.getRGB());
				}
			}

			this.blocked = blk;
			this.occDebug = dbg;

		} catch (Exception e) {
			throw new RuntimeException("Failed to build blocked grid from mask: " + e.getMessage(), e);
		}
	}

	public boolean[][] getBlocked() {
		buildIfNeeded(false);
		return blocked;
	}

	public BufferedImage getOccDebug() {
		buildIfNeeded(false);
		return occDebug;
	}

	private int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

	// factory (BL) -> image px (TL)
	private int[] factoryToImagePx(double xBl, double yBl, int imgW, int imgH) {
		xBl = Math.max(0, Math.min(props.getFactoryWidth(), xBl));
		yBl = Math.max(0, Math.min(props.getFactoryHeight(), yBl));

		int px = (int) Math.round((xBl / props.getFactoryWidth()) * (imgW - 1));
		int py = (int) Math.round(((props.getFactoryHeight() - yBl) / props.getFactoryHeight()) * (imgH - 1));
		px = clamp(px, 0, imgW - 1);
		py = clamp(py, 0, imgH - 1);
		return new int[]{px, py};
	}

	private int getGray(BufferedImage img, int x, int y) {
		int rgb = img.getRGB(x, y);
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = (rgb) & 0xFF;
		return (r + g + b) / 3;
	}

	// 파이썬 radius=0.6 목적(노이즈 완화) → 가벼운 3x3 평균 블러
	private BufferedImage gaussianBlur3x3(BufferedImage src) {
		int w = src.getWidth(), h = src.getHeight();
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int sum = 0, n = 0;
				for (int dy = -1; dy <= 1; dy++) {
					for (int dx = -1; dx <= 1; dx++) {
						int xx = clamp(x + dx, 0, w - 1);
						int yy = clamp(y + dy, 0, h - 1);
						sum += getGray(src, xx, yy);
						n++;
					}
				}
				int v = sum / Math.max(1, n);
				int rgb = (v << 16) | (v << 8) | v;
				out.setRGB(x, y, rgb);
			}
		}
		return out;
	}
}
