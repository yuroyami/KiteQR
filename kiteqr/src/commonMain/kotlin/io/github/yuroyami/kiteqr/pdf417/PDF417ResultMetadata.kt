/*
 * Copyright 2013 ZXing authors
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
// Ported to Kotlin for KiteQR from ZXing core/.../pdf417/PDF417ResultMetadata.java (Apache-2.0).

package io.github.yuroyami.kiteqr.pdf417

/**
 * @author Guenther Grau
 */
class PDF417ResultMetadata {

  private var segmentIndex: Int = 0
  private var fileId: String? = null
  private var lastSegment: Boolean = false
  private var segmentCount: Int = -1
  private var sender: String? = null
  private var addressee: String? = null
  private var fileName: String? = null
  private var fileSize: Long = -1
  private var timestamp: Long = -1
  private var checksum: Int = -1
  private var optionalData: IntArray? = null

  /**
   * The Segment ID represents the segment of the whole file distributed over different symbols.
   *
   * @return File segment index
   */
  fun getSegmentIndex(): Int {
    return segmentIndex
  }

  fun setSegmentIndex(segmentIndex: Int) {
    this.segmentIndex = segmentIndex
  }

  /**
   * Is the same for each related PDF417 symbol
   *
   * @return File ID
   */
  fun getFileId(): String? {
    return fileId
  }

  fun setFileId(fileId: String?) {
    this.fileId = fileId
  }

  /**
   * @return always null
   * @deprecated use dedicated already parsed fields
   */
  @Deprecated("use dedicated already parsed fields")
  fun getOptionalData(): IntArray? {
    return optionalData
  }

  /**
   * @param optionalData old optional data format as int array
   * @deprecated parse and use new fields
   */
  @Deprecated("parse and use new fields")
  fun setOptionalData(optionalData: IntArray?) {
    this.optionalData = optionalData
  }


  /**
   * @return true if it is the last segment
   */
  fun isLastSegment(): Boolean {
    return lastSegment
  }

  fun setLastSegment(lastSegment: Boolean) {
    this.lastSegment = lastSegment
  }

  /**
   * @return count of segments, -1 if not set
   */
  fun getSegmentCount(): Int {
    return segmentCount
  }

  fun setSegmentCount(segmentCount: Int) {
    this.segmentCount = segmentCount
  }

  fun getSender(): String? {
    return sender
  }

  fun setSender(sender: String?) {
    this.sender = sender
  }

  fun getAddressee(): String? {
    return addressee
  }

  fun setAddressee(addressee: String?) {
    this.addressee = addressee
  }

  /**
   * Filename of the encoded file
   *
   * @return filename
   */
  fun getFileName(): String? {
    return fileName
  }

  fun setFileName(fileName: String?) {
    this.fileName = fileName
  }

  /**
   * filesize in bytes of the encoded file
   *
   * @return filesize in bytes, -1 if not set
   */
  fun getFileSize(): Long {
    return fileSize
  }

  fun setFileSize(fileSize: Long) {
    this.fileSize = fileSize
  }

  /**
   * 16-bit CRC checksum using CCITT-16
   *
   * @return crc checksum, -1 if not set
   */
  fun getChecksum(): Int {
    return checksum
  }

  fun setChecksum(checksum: Int) {
    this.checksum = checksum
  }

  /**
   * unix epock timestamp, elapsed seconds since 1970-01-01
   *
   * @return elapsed seconds, -1 if not set
   */
  fun getTimestamp(): Long {
    return timestamp
  }

  fun setTimestamp(timestamp: Long) {
    this.timestamp = timestamp
  }

}
