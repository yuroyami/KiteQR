/*
 * Copyright 2007 ZXing authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
// Ported to Kotlin for KiteQR from ZXing core/.../BitMatrix.java (Apache-2.0).

package io.github.yuroyami.kiteqr.common

/**
 * Represents a 2D matrix of bits. In function arguments below, and throughout the common
 * module, x is the column position, and y is the row position. The ordering is always x, y.
 * The origin is at the top-left.
 *
 * Internally the bits are represented in a 1-D array of 32-bit ints. However, each row begins
 * with a new int. This is done intentionally so that we can copy out a row into a BitArray very
 * efficiently.
 *
 * The ordering of bits is row-major. Within each int, the least significant bits are used first,
 * meaning they represent lower x values. This is compatible with BitArray's implementation.
 *
 */
class BitMatrix private constructor(
  private var width: Int,
  private var height: Int,
  private var rowSize: Int,
  private var bits: IntArray,
) {

  /**
   * Creates an empty square `BitMatrix`.
   *
   * @param dimension height and width
   */
  constructor(dimension: Int) : this(dimension, dimension)

  /**
   * Creates an empty `BitMatrix`.
   *
   * @param width bit matrix width
   * @param height bit matrix height
   */
  constructor(width: Int, height: Int) : this(
    width,
    height,
    (width + 31) / 32,
    run {
      if (width < 1 || height < 1) {
        throw IllegalArgumentException("Both dimensions must be greater than 0")
      }
      if (width > Int.MAX_VALUE - 31 || ((width + 31) / 32).toLong() * height > Int.MAX_VALUE) {
        throw IllegalArgumentException("A matrix of $width x $height is too large")
      }
      IntArray(((width + 31) / 32) * height)
    },
  )

  /** The index of the int with the given bit. JavaScript does not check array indices, so this does. */
  private fun offset(x: Int, y: Int): Int {
    val offset = y * rowSize + (x / 32)
    if (offset < 0 || offset >= bits.size) {
      throw IndexOutOfBoundsException("($x, $y) is outside a matrix of $width x $height")
    }
    return offset
  }

  /**
   * Gets the requested bit, where true means black.
   *
   * @param x The horizontal component (i.e. which column)
   * @param y The vertical component (i.e. which row)
   * @return value of given bit in matrix
   */
  fun get(x: Int, y: Int): Boolean {
    val offset = offset(x, y)
    return ((bits[offset] ushr (x and 0x1f)) and 1) != 0
  }

  /**
   * Sets the given bit to true.
   *
   * @param x The horizontal component (i.e. which column)
   * @param y The vertical component (i.e. which row)
   */
  fun set(x: Int, y: Int) {
    val offset = offset(x, y)
    bits[offset] = bits[offset] or (1 shl (x and 0x1f))
  }

  fun unset(x: Int, y: Int) {
    val offset = offset(x, y)
    bits[offset] = bits[offset] and (1 shl (x and 0x1f)).inv()
  }

  /**
   * Flips the given bit.
   *
   * @param x The horizontal component (i.e. which column)
   * @param y The vertical component (i.e. which row)
   */
  fun flip(x: Int, y: Int) {
    val offset = offset(x, y)
    bits[offset] = bits[offset] xor (1 shl (x and 0x1f))
  }

  /**
   * Flips every bit in the matrix.
   */
  fun flip() {
    val max = bits.size
    for (i in 0 until max) {
      bits[i] = bits[i].inv()
    }
    if (width % 32 != 0) {
      // Keep the unused bits after the last column at 0
      val lastWordMask = (1 shl (width % 32)) - 1
      for (i in rowSize - 1 until max step rowSize) {
        bits[i] = bits[i] and lastWordMask
      }
    }
  }

  /**
   * Exclusive-or (XOR): Flip the bit in this `BitMatrix` if the corresponding
   * mask bit is set.
   *
   * @param mask XOR mask
   */
  fun xor(mask: BitMatrix) {
    if (width != mask.width || height != mask.height || rowSize != mask.rowSize) {
      throw IllegalArgumentException("input matrix dimensions do not match")
    }
    val rowArray = BitArray(width)
    for (y in 0 until height) {
      val offset = y * rowSize
      val row = mask.getRow(y, rowArray).getBitArray()
      for (x in 0 until rowSize) {
        bits[offset + x] = bits[offset + x] xor row[x]
      }
    }
  }

  /**
   * Clears all bits (sets to false).
   */
  fun clear() {
    val max = bits.size
    for (i in 0 until max) {
      bits[i] = 0
    }
  }

  /**
   * Sets a square region of the bit matrix to true.
   *
   * @param left The horizontal position to begin at (inclusive)
   * @param top The vertical position to begin at (inclusive)
   * @param width The width of the region
   * @param height The height of the region
   */
  fun setRegion(left: Int, top: Int, width: Int, height: Int) {
    if (top < 0 || left < 0) {
      throw IllegalArgumentException("Left and top must be nonnegative")
    }
    if (height < 1 || width < 1) {
      throw IllegalArgumentException("Height and width must be at least 1")
    }
    val right = left + width
    val bottom = top + height
    if (bottom > this.height || right > this.width) {
      throw IllegalArgumentException("The region must fit inside the matrix")
    }
    for (y in top until bottom) {
      val offset = y * rowSize
      for (x in left until right) {
        bits[offset + (x / 32)] = bits[offset + (x / 32)] or (1 shl (x and 0x1f))
      }
    }
  }

  /**
   * A fast method to retrieve one row of data from the matrix as a BitArray.
   *
   * @param y The row to retrieve
   * @param row An optional caller-allocated BitArray, will be allocated if null or too small
   * @return The resulting BitArray - this reference should always be used even when passing
   *         your own row
   */
  fun getRow(y: Int, row: BitArray?): BitArray {
    requireRow(y)
    val result: BitArray = if (row == null || row.getSize() < width) {
      BitArray(width)
    } else {
      row.clear()
      row
    }
    val offset = y * rowSize
    for (x in 0 until rowSize) {
      result.setBulk(x * 32, bits[offset + x])
    }
    return result
  }

  private fun requireRow(y: Int) {
    if (y < 0 || y >= height) {
      throw IndexOutOfBoundsException("Row $y is outside a matrix of $width x $height")
    }
  }

  /**
   * @param y row to set
   * @param row [BitArray] to copy from
   */
  fun setRow(y: Int, row: BitArray) {
    requireRow(y)
    row.getBitArray().copyInto(bits, y * rowSize, 0, rowSize)
  }

  /**
   * Modifies this `BitMatrix` to represent the same but rotated the given degrees (0, 90, 180, 270)
   *
   * @param degrees number of degrees to rotate through counter-clockwise (0, 90, 180, 270)
   */
  fun rotate(degrees: Int) {
    when (degrees % 360) {
      0 -> return
      90 -> {
        rotate90()
        return
      }
      180 -> {
        rotate180()
        return
      }
      270 -> {
        rotate90()
        rotate180()
        return
      }
    }
    throw IllegalArgumentException("degrees must be a multiple of 0, 90, 180, or 270")
  }

  /**
   * Modifies this `BitMatrix` to represent the same but rotated 180 degrees
   */
  fun rotate180() {
    var topRow = BitArray(width)
    var bottomRow = BitArray(width)
    val maxHeight = (height + 1) / 2
    for (i in 0 until maxHeight) {
      topRow = getRow(i, topRow)
      val bottomRowIndex = height - 1 - i
      bottomRow = getRow(bottomRowIndex, bottomRow)
      topRow.reverse()
      bottomRow.reverse()
      setRow(i, bottomRow)
      setRow(bottomRowIndex, topRow)
    }
  }

  /**
   * Modifies this `BitMatrix` to represent the same but rotated 90 degrees counterclockwise
   */
  fun rotate90() {
    val newWidth = height
    val newHeight = width
    val newRowSize = (newWidth + 31) / 32
    val newBits = IntArray(newRowSize * newHeight)

    for (y in 0 until height) {
      for (x in 0 until width) {
        val offset = y * rowSize + (x / 32)
        if (((bits[offset] ushr (x and 0x1f)) and 1) != 0) {
          val newOffset = (newHeight - 1 - x) * newRowSize + (y / 32)
          newBits[newOffset] = newBits[newOffset] or (1 shl (y and 0x1f))
        }
      }
    }
    width = newWidth
    height = newHeight
    rowSize = newRowSize
    bits = newBits
  }

  /**
   * This is useful in detecting the enclosing rectangle of a 'pure' barcode.
   *
   * @return `left,top,width,height` enclosing rectangle of all 1 bits, or null if it is all white
   */
  fun getEnclosingRectangle(): IntArray? {
    var left = width
    var top = height
    var right = -1
    var bottom = -1

    for (y in 0 until height) {
      for (x32 in 0 until rowSize) {
        val theBits = bits[y * rowSize + x32]
        if (theBits != 0) {
          if (y < top) {
            top = y
          }
          if (y > bottom) {
            bottom = y
          }
          if (x32 * 32 < left) {
            var bit = 0
            while ((theBits shl (31 - bit)) == 0) {
              bit++
            }
            if ((x32 * 32 + bit) < left) {
              left = x32 * 32 + bit
            }
          }
          if (x32 * 32 + 31 > right) {
            var bit = 31
            while ((theBits ushr bit) == 0) {
              bit--
            }
            if ((x32 * 32 + bit) > right) {
              right = x32 * 32 + bit
            }
          }
        }
      }
    }

    if (right < left || bottom < top) {
      return null
    }

    return intArrayOf(left, top, right - left + 1, bottom - top + 1)
  }

  /**
   * This is useful in detecting a corner of a 'pure' barcode.
   *
   * @return `x,y` coordinate of top-left-most 1 bit, or null if it is all white
   */
  fun getTopLeftOnBit(): IntArray? {
    var bitsOffset = 0
    while (bitsOffset < bits.size && bits[bitsOffset] == 0) {
      bitsOffset++
    }
    if (bitsOffset == bits.size) {
      return null
    }
    val y = bitsOffset / rowSize
    var x = (bitsOffset % rowSize) * 32

    val theBits = bits[bitsOffset]
    var bit = 0
    while ((theBits shl (31 - bit)) == 0) {
      bit++
    }
    x += bit
    return intArrayOf(x, y)
  }

  fun getBottomRightOnBit(): IntArray? {
    var bitsOffset = bits.size - 1
    while (bitsOffset >= 0 && bits[bitsOffset] == 0) {
      bitsOffset--
    }
    if (bitsOffset < 0) {
      return null
    }

    val y = bitsOffset / rowSize
    var x = (bitsOffset % rowSize) * 32

    val theBits = bits[bitsOffset]
    var bit = 31
    while ((theBits ushr bit) == 0) {
      bit--
    }
    x += bit

    return intArrayOf(x, y)
  }

  /**
   * @return The width of the matrix
   */
  fun getWidth(): Int {
    return width
  }

  /**
   * @return The height of the matrix
   */
  fun getHeight(): Int {
    return height
  }

  /**
   * @return The row size of the matrix
   */
  fun getRowSize(): Int {
    return rowSize
  }

  override fun equals(other: Any?): Boolean {
    if (other !is BitMatrix) {
      return false
    }
    return width == other.width && height == other.height && rowSize == other.rowSize &&
      bits.contentEquals(other.bits)
  }

  override fun hashCode(): Int {
    var hash = width
    hash = 31 * hash + width
    hash = 31 * hash + height
    hash = 31 * hash + rowSize
    hash = 31 * hash + bits.contentHashCode()
    return hash
  }

  /**
   * @return string representation using "X" for set and " " for unset bits
   */
  override fun toString(): String {
    return toString("X ", "  ")
  }

  /**
   * @param setString representation of a set bit
   * @param unsetString representation of an unset bit
   * @return string representation of entire matrix utilizing given strings
   */
  fun toString(setString: String, unsetString: String): String {
    return buildToString(setString, unsetString, "\n")
  }

  /**
   * @param setString representation of a set bit
   * @param unsetString representation of an unset bit
   * @param lineSeparator newline character in string representation
   * @return string representation of entire matrix utilizing given strings and line separator
   */
  @Deprecated("call toString(String,String) only, which uses \\n line separator always")
  fun toString(setString: String, unsetString: String, lineSeparator: String): String {
    return buildToString(setString, unsetString, lineSeparator)
  }

  private fun buildToString(setString: String, unsetString: String, lineSeparator: String): String {
    val result = StringBuilder(height * (width + 1))
    for (y in 0 until height) {
      for (x in 0 until width) {
        result.append(if (get(x, y)) setString else unsetString)
      }
      result.append(lineSeparator)
    }
    return result.toString()
  }

  fun clone(): BitMatrix {
    return BitMatrix(width, height, rowSize, bits.copyOf())
  }

  companion object {
    /**
     * Interprets a 2D array of booleans as a `BitMatrix`, where "true" means an "on" bit.
     *
     * @param image bits of the image, as a row-major 2D array. Elements are arrays representing rows
     * @return `BitMatrix` representation of image
     */
    fun parse(image: Array<BooleanArray>): BitMatrix {
      val height = image.size
      val width = image[0].size
      val bits = BitMatrix(width, height)
      for (i in 0 until height) {
        val imageI = image[i]
        for (j in 0 until width) {
          if (imageI[j]) {
            bits.set(j, i)
          }
        }
      }
      return bits
    }

    fun parse(stringRepresentation: String?, setString: String, unsetString: String): BitMatrix {
      if (stringRepresentation == null) {
        throw IllegalArgumentException()
      }

      val bits = BooleanArray(stringRepresentation.length)
      var bitsPos = 0
      var rowStartPos = 0
      var rowLength = -1
      var nRows = 0
      var pos = 0
      while (pos < stringRepresentation.length) {
        if (stringRepresentation[pos] == '\n' ||
          stringRepresentation[pos] == '\r'
        ) {
          if (bitsPos > rowStartPos) {
            if (rowLength == -1) {
              rowLength = bitsPos - rowStartPos
            } else if (bitsPos - rowStartPos != rowLength) {
              throw IllegalArgumentException("row lengths do not match")
            }
            rowStartPos = bitsPos
            nRows++
          }
          pos++
        } else if (stringRepresentation.startsWith(setString, pos)) {
          pos += setString.length
          bits[bitsPos] = true
          bitsPos++
        } else if (stringRepresentation.startsWith(unsetString, pos)) {
          pos += unsetString.length
          bits[bitsPos] = false
          bitsPos++
        } else {
          throw IllegalArgumentException(
            "illegal character encountered: " + stringRepresentation.substring(pos),
          )
        }
      }

      // no EOL at end?
      if (bitsPos > rowStartPos) {
        if (rowLength == -1) {
          rowLength = bitsPos - rowStartPos
        } else if (bitsPos - rowStartPos != rowLength) {
          throw IllegalArgumentException("row lengths do not match")
        }
        nRows++
      }

      val matrix = BitMatrix(rowLength, nRows)
      for (i in 0 until bitsPos) {
        if (bits[i]) {
          matrix.set(i % rowLength, i / rowLength)
        }
      }
      return matrix
    }
  }
}
