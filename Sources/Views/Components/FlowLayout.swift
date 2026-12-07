import SwiftUI

/// Horizontal wrapping layout for tag/chip rows in SwiftUI.
struct FlowLayout: Layout, Sendable {
    var spacing: CGFloat = 6

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let maxWidth = proposal.width ?? .infinity
        var currentX: CGFloat = 0
        var currentY: CGFloat = 0
        var rowHeight: CGFloat = 0
        var usedWidth: CGFloat = 0

        for subview in subviews {
            let size = subview.sizeThatFits(
                ProposedViewSize(width: maxWidth.isFinite ? maxWidth : nil, height: nil)
            )
            let clampedWidth = maxWidth.isFinite ? min(size.width, maxWidth) : size.width
            if currentX > 0 && currentX + clampedWidth > maxWidth {
                currentX = 0
                currentY += rowHeight + spacing
                rowHeight = 0
            }
            usedWidth = max(usedWidth, currentX + clampedWidth)
            currentX += clampedWidth + spacing
            rowHeight = max(rowHeight, size.height)
        }

        return CGSize(
            width: maxWidth.isFinite ? min(maxWidth, usedWidth) : usedWidth,
            height: currentY + rowHeight
        )
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var currentX = bounds.minX
        var currentY = bounds.minY
        var rowHeight: CGFloat = 0

        for subview in subviews {
            let maxRowWidth = bounds.width
            let size = subview.sizeThatFits(ProposedViewSize(width: maxRowWidth, height: nil))
            let clampedWidth = min(size.width, maxRowWidth)
            if currentX > bounds.minX && currentX + clampedWidth > bounds.maxX {
                currentX = bounds.minX
                currentY += rowHeight + spacing
                rowHeight = 0
            }
            subview.place(
                at: CGPoint(x: currentX, y: currentY),
                proposal: ProposedViewSize(width: clampedWidth, height: size.height)
            )
            currentX += clampedWidth + spacing
            rowHeight = max(rowHeight, size.height)
        }
    }
}
