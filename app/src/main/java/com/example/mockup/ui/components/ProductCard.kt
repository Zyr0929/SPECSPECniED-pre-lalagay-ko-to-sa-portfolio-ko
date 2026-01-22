package com.example.mockup.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api // <-- NEW
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.mockup.R
import com.example.mockup.ui.theme.MockupTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductCard(
    title: String,
    price: String,
    onClick: () -> Unit,
    onAddToCartClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Image(
                painter = painterResource(id = R.drawable.icon),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(MaterialTheme.shapes.medium)
            )
            // ... (rest of the composable is the same)
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = price,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onAddToCartClick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = "Add to Cart")
            }
        }
    }
}


@Preview(showBackground = true, name = "Light Mode")
@Composable
fun ProductCardPreview() {
    MockupTheme(darkTheme = false) {
        ProductCard(
            title = "Organic Green Tea",
            price = "$9.99",
            onClick = {},
            onAddToCartClick = {}
        )
    }
}

@Preview(showBackground = true, name = "Dark Mode")
@Composable
fun ProductCardDarkPreview() {
    MockupTheme(darkTheme = true) {
        ProductCard(
            title = "Organic Green Tea",
            price = "$9.99",
            onClick = {},
            onAddToCartClick = {}
        )
    }
}