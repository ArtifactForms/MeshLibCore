package mesh.analysis;

import java.util.BitSet;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import math.Vector3f;
import mesh.FaceView;
import mesh.Mesh;

public final class MeshAnalysis {

  private static final double DEFAULT_PLANAR_TOLERANCE = 1e-5;

  /**
   * Minimum squared sine of the angle between the reference vectors. Used to reject numerically
   * near-collinear configurations.
   */
  private static final double SIN_SQUARED_EPSILON = 1e-12;

  /**
   * Initial capacity for reusable face vertex coordinate buffers. Buffers grow geometrically to
   * support arbitrary n-gons.
   */
  private static final int INITIAL_VERTEX_BUFFER_CAPACITY = 32;

  /**
   * Threshold below which duplicate vertex detection uses a zero-allocation O(N^2) scan instead of
   * a reusable BitSet.
   */
  private static final int SMALL_FACE_DUPLICATE_SCAN_LIMIT = 16;

  private MeshAnalysis() {}

  /**
   * Represents a unique edge in the mesh, defined by two vertex indices. The order of indices is
   * normalized (smaller index first) to allow for correct hash-based comparison in a Set.
   */
  private record Edge(int a, int b) {}

  /**
   * Calculates the total number of unique edges in the mesh.
   *
   * <p>This method iterates through all faces and their edges. To ensure that shared edges between
   * adjacent faces are only counted once, it normalizes each edge by storing the smaller vertex
   * index first.
   *
   * <p><b>Time Complexity:</b> O(F * N), where
   *
   * <ul>
   *   <li>F = total number of faces in the mesh
   *   <li>N = maximum number of vertices per face
   * </ul>
   *
   * @param mesh the mesh to analyze
   * @return the number of unique edges in the mesh
   * @throws NullPointerException if {@code mesh} is null
   */
  public static int edgeCount(Mesh mesh) {
    Objects.requireNonNull(mesh, "mesh must not be null");

    int faceCount = mesh.getFaceCount();
    if (faceCount == 0) {
      return 0;
    }

    // In a typical manifold mesh, E ≈ 1.5 * F (triangles) to 2 * F (quads).
    Set<Edge> edges = new HashSet<Edge>(faceCount * 2);

    for (int faceIndex = 0; faceIndex < faceCount; faceIndex++) {
      FaceView face = mesh.getFaceAt(faceIndex);
      int n = face.getVertexCount();

      for (int vertexIndex = 0; vertexIndex < n; vertexIndex++) {
        int v0 = face.getIndexAt(vertexIndex);
        int v1 = face.getIndexAt((vertexIndex + 1) % n);

        int a = Math.min(v0, v1);
        int b = Math.max(v0, v1);

        edges.add(new Edge(a, b));
      }
    }

    return edges.size();
  }

  /**
   * Checks whether the mesh contains any loose (unreferenced) vertices or invalid indices.
   *
   * <p>A vertex is considered <i>loose</i> if it is not referenced by any face index in the mesh.
   * An index is considered <i>invalid</i> if it is outside the range {@code [0, vertexCount)}.
   *
   * <p>This method operates purely on vertex indices and does not mutate the mesh.
   *
   * <p><b>Time Complexity:</b> O(V + F), where
   *
   * <ul>
   *   <li>V = number of vertices
   *   <li>F = total number of face indices
   * </ul>
   *
   * @param mesh the mesh to validate
   * @return {@code true} if every vertex is referenced by at least one face, {@code false} if one
   *     or more loose vertices are found
   * @throws NullPointerException if {@code mesh} is null
   * @throws IllegalArgumentException if a face contains an index outside the valid vertex range
   */
  public static boolean meshHasNoLooseVertices(Mesh mesh) {
    Objects.requireNonNull(mesh, "mesh must not be null");

    int vertexCount = mesh.getVertexCount();
    boolean[] used = new boolean[vertexCount];

    for (int faceIndex = 0; faceIndex < mesh.getFaceCount(); faceIndex++) {
      FaceView face = mesh.getFaceAt(faceIndex);
      for (int i = 0; i < face.getVertexCount(); i++) {
        int index = face.getIndexAt(i);

        if (index < 0 || index >= vertexCount) {
          throw new IllegalArgumentException(
              "Face "
                  + faceIndex
                  + " contains invalid vertex index: "
                  + index
                  + ". Vertex count is: "
                  + vertexCount);
        }

        used[index] = true;
      }
    }

    for (boolean isUsed : used) {
      if (!isUsed) {
        return false; // found loose vertex
      }
    }

    return true;
  }

  /**
   * Checks if all faces in the mesh are valid (non-degenerate). A face is degenerate if it has
   * fewer than 3 vertices or if the vertices are not unique.
   *
   * <p><b>Time Complexity:</b> O(F * N), where
   *
   * <ul>
   *   <li>F = number of faces
   *   <li>N = maximum number of vertices per face (usually 3 or 4)
   * </ul>
   *
   * @param mesh the mesh to validate
   * @return true if all faces are valid, false if one or more degenerate faces are found
   * @throws NullPointerException if {@code mesh} is null
   */
  public static boolean checkFaceIntegrity(Mesh mesh) {
    Objects.requireNonNull(mesh, "mesh must not be null");

    BitSet seenIndices = null;

    for (int faceIndex = 0; faceIndex < mesh.getFaceCount(); faceIndex++) {
      FaceView face = mesh.getFaceAt(faceIndex);
      int n = face.getVertexCount();

      if (n < 3) {
        return false;
      }

      if (n <= SMALL_FACE_DUPLICATE_SCAN_LIMIT) {
        // Zero-allocation duplicate check for triangles, quads, and small n-gons
        for (int i = 0; i < n; i++) {
          int vi = face.getIndexAt(i);
          for (int j = i + 1; j < n; j++) {
            if (vi == face.getIndexAt(j)) {
              return false;
            }
          }
        }
      } else {
        // Reusable BitSet for large n-gons to avoid per-face HashSet allocations
        if (seenIndices == null) {
          seenIndices = new BitSet(mesh.getVertexCount());
        } else {
          seenIndices.clear();
        }

        for (int i = 0; i < n; i++) {
          int idx = face.getIndexAt(i);
          if (idx < 0 || seenIndices.get(idx)) {
            return false;
          }
          seenIndices.set(idx);
        }
      }
    }
    return true;
  }

  /**
   * Verifies whether the mesh satisfies the Euler characteristic for closed, genus-0 manifold
   * meshes.
   *
   * <p>The Euler characteristic is defined as:
   *
   * <pre>
   * V - E + F = 2
   * </pre>
   *
   * where:
   *
   * <ul>
   *   <li>V = number of vertices
   *   <li>E = number of edges
   *   <li>F = number of faces
   * </ul>
   *
   * <p>This condition holds for closed convex polyhedra (topological spheres).
   *
   * <p><b>Note:</b> This check is only valid for closed manifold meshes without holes or
   * boundaries.
   *
   * @param mesh the mesh to validate
   * @return {@code true} if the Euler characteristic equals 2, {@code false} otherwise
   * @throws NullPointerException if {@code mesh} is null
   */
  public static boolean fulfillsEulerCharacteristic(Mesh mesh) {
    Objects.requireNonNull(mesh, "mesh must not be null");

    int edgeCount = edgeCount(mesh);
    int faceCount = mesh.getFaceCount();
    int vertexCount = mesh.getVertexCount();
    int actual = vertexCount - edgeCount + faceCount;
    return actual == 2;
  }

  /**
   * Checks whether all vertices of the given mesh contain valid, finite coordinates.
   *
   * <p>A vertex is considered valid if it is not {@code null} and all its coordinates (x, y, z) are
   * neither {@code NaN} nor infinite.
   *
   * @param mesh the mesh whose vertices should be validated
   * @return {@code true} if the mesh is not {@code null} and all vertices contain valid finite
   *     coordinates; {@code false} otherwise
   */
  public static boolean hasOnlyFiniteVertices(Mesh mesh) {
    if (mesh == null) {
      return false;
    }

    for (int i = 0; i < mesh.getVertexCount(); i++) {
      if (!Vector3f.isValid(mesh.getVertexAt(i))) {
        return false;
      }
    }

    return true;
  }

  /**
   * Checks whether all faces of the mesh are planar using the default tolerance.
   *
   * <p>A face is considered planar if it has at least three valid, non-collinear vertices and all
   * vertices lie within the specified distance tolerance from a common plane.
   *
   * @param mesh the mesh to analyze
   * @return {@code true} if all faces are planar, or if the mesh has no faces; {@code false}
   *     otherwise
   * @throws NullPointerException if {@code mesh} is null
   */
  public static boolean hasPlanarFaces(Mesh mesh) {
    return hasPlanarFaces(mesh, DEFAULT_PLANAR_TOLERANCE);
  }

  /**
   * Checks whether all faces of the mesh are planar within the given tolerance.
   *
   * <p>Supports triangles, quads, pentagons, and arbitrary n-gons. Faces with fewer than three
   * vertices, invalid coordinates (NaN or infinity), or degenerate geometry (collinear or
   * coincident vertices) are considered non-planar. Numerically near-collinear configurations are
   * also considered degenerate.
   *
   * <p>The tolerance represents the maximum allowed orthogonal distance from the face plane,
   * expressed in the mesh coordinate units. It is an absolute distance tolerance, not a relative
   * one.
   *
   * @param mesh the mesh to analyze
   * @param tolerance maximum allowed distance from the face plane; must be finite and non-negative
   * @return {@code true} if all faces are planar, or if the mesh has no faces; {@code false}
   *     otherwise
   * @throws NullPointerException if {@code mesh} is null
   * @throws IllegalArgumentException if {@code tolerance} is negative, NaN, or infinite
   */
  public static boolean hasPlanarFaces(Mesh mesh, double tolerance) {
    Objects.requireNonNull(mesh, "mesh must not be null");

    if (!Double.isFinite(tolerance) || tolerance < 0.0) {
      throw new IllegalArgumentException(
          "tolerance must be finite and non-negative, got: " + tolerance);
    }

    final int faceCount = mesh.getFaceCount();

    if (faceCount == 0) {
      return true;
    }

    // Reusable buffers to minimize allocations and GC pressure.
    int capacity = INITIAL_VERTEX_BUFFER_CAPACITY;
    double[] x = new double[capacity];
    double[] y = new double[capacity];
    double[] z = new double[capacity];

    for (int faceIndex = 0; faceIndex < faceCount; faceIndex++) {
      FaceView face = mesh.getFaceAt(faceIndex);
      int vertexCount = face.getVertexCount();

      if (vertexCount < 3) {
        return false;
      }

      // Grow buffers geometrically to support arbitrary n-gons.
      if (vertexCount > capacity) {
        capacity = growBufferCapacity(capacity, vertexCount);

        x = new double[capacity];
        y = new double[capacity];
        z = new double[capacity];
      }

      // Load and validate vertices while computing the centroid.
      double cx = 0.0;
      double cy = 0.0;
      double cz = 0.0;

      for (int i = 0; i < vertexCount; i++) {
        Vector3f vertex = mesh.getVertexAt(face.getIndexAt(i));

        if (!Vector3f.isValid(vertex)) {
          return false;
        }

        x[i] = vertex.x;
        y[i] = vertex.y;
        z[i] = vertex.z;

        cx += x[i];
        cy += y[i];
        cz += z[i];
      }

      cx /= vertexCount;
      cy /= vertexCount;
      cz /= vertexCount;

      // Find the vertex farthest from the centroid.
      double ax = 0.0;
      double ay = 0.0;
      double az = 0.0;
      double maxALenSq = 0.0;
      int maxAIndex = -1;

      for (int i = 0; i < vertexCount; i++) {
        double dx = x[i] - cx;
        double dy = y[i] - cy;
        double dz = z[i] - cz;

        double lenSq = dx * dx + dy * dy + dz * dz;

        if (lenSq > maxALenSq) {
          maxALenSq = lenSq;
          ax = dx;
          ay = dy;
          az = dz;
          maxAIndex = i;
        }
      }

      // All vertices coincide with the centroid.
      if (maxALenSq == 0.0) {
        return false;
      }

      // Find the most stable normal using the largest cross product.
      double nx = 0.0;
      double ny = 0.0;
      double nz = 0.0;
      double bestCrossLenSq = 0.0;

      for (int i = 0; i < vertexCount; i++) {
        if (i == maxAIndex) {
          continue;
        }

        double bx = x[i] - cx;
        double by = y[i] - cy;
        double bz = z[i] - cz;

        double bLenSq = bx * bx + by * by + bz * bz;

        if (bLenSq == 0.0) {
          continue;
        }

        double crossX = ay * bz - az * by;
        double crossY = az * bx - ax * bz;
        double crossZ = ax * by - ay * bx;

        double crossLenSq = crossX * crossX + crossY * crossY + crossZ * crossZ;

        // Scale-independent test for near-collinear vectors.
        double relativeCrossSq = (crossLenSq / maxALenSq) / bLenSq;

        if (relativeCrossSq > SIN_SQUARED_EPSILON && crossLenSq > bestCrossLenSq) {
          bestCrossLenSq = crossLenSq;
          nx = crossX;
          ny = crossY;
          nz = crossZ;
        }
      }

      // No sufficiently stable plane normal could be found.
      if (bestCrossLenSq == 0.0) {
        return false;
      }

      // Three non-degenerate vertices always define a plane.
      if (vertexCount == 3) {
        continue;
      }

      // Normalize the plane normal.
      double invNormalLength = 1.0 / Math.sqrt(bestCrossLenSq);

      nx *= invNormalLength;
      ny *= invNormalLength;
      nz *= invNormalLength;

      // Check the orthogonal distance of every vertex from the plane.
      for (int i = 0; i < vertexCount; i++) {
        double dx = x[i] - cx;
        double dy = y[i] - cy;
        double dz = z[i] - cz;

        double distance = Math.abs(nx * dx + ny * dy + nz * dz);

        if (distance > tolerance) {
          return false;
        }
      }
    }

    return true;
  }

  /**
   * Calculates a geometrically increased buffer capacity.
   *
   * @param currentCapacity current buffer capacity
   * @param requiredCapacity minimum required capacity
   * @return the new buffer capacity
   * @throws IllegalArgumentException if the required capacity is invalid
   * @throws OutOfMemoryError if the required capacity exceeds the supported integer range
   */
  private static int growBufferCapacity(int currentCapacity, int requiredCapacity) {
    if (requiredCapacity < 0 || currentCapacity < 1) {
      throw new IllegalArgumentException("Invalid buffer capacity");
    }

    int newCapacity = currentCapacity;

    while (newCapacity < requiredCapacity) {
      if (newCapacity > Integer.MAX_VALUE / 2) {
        newCapacity = Integer.MAX_VALUE;
      } else {
        newCapacity *= 2;
      }

      if (newCapacity < requiredCapacity && newCapacity == Integer.MAX_VALUE) {
        throw new OutOfMemoryError("Required vertex buffer is too large");
      }
    }

    return newCapacity;
  }
}
